# Exécuter avec Spring Data

Spring Query Builder rend deux objets standard, une `Specification` et un `Sort`. Toute l'exécution est celle de Spring Data.

| Besoin | Appel |
|---|---|
| une page | `findAll(query.where().and(…), pageRequest)` |
| une ligne, avec ses relations demandées | `findOne(query.where().and(laLigne).and(…))` |
| une liste projetée, la première ligne, un compte | `findBy(query.where(), q -> q.as(…).page(pageRequest))`, `q.first()`, `q.count()` |
| des sommes ou des regroupements | une méthode d'un fragment de dépôt qui reçoit `query.where().and(…)` et l'applique par `toPredicate` (Spring Data ne regroupe pas) |

Les relations demandées par `include` sont chargées par `where()` quand Spring Data lit des entités (`findAll`, `findOne`, `findBy(…).first()`, `.page()` de l'entité). Un compte, un `exists` et une projection les ignorent.

## La pagination

La bibliothèque ne lit ni `page` ni `paginate`. Le support web de Spring Data les lit dans un `Pageable`, avec des noms que tu règles dans `application.properties` (voir l'exemple) : `spring.data.web.pageable.size-parameter`, `page-parameter`, `one-indexed-parameters` et `max-page-size`.

Pour appliquer l'ordre lu par la bibliothèque, construis la requête de page avec la page de Spring et le tri de la bibliothèque :

```java
PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
```

Si deux lignes ont la même valeur pour la clé de tri, leur ordre entre deux pages n'est pas défini : ajoute une clé unique en dernier, par exemple `defaultSort("-order_date", "id")` avec `sortable(property("id"))`.

## Ajouter une condition

Une condition de l'application (une `Specification`) se relie à `where()` par `and`. Une méthode sur mesure la reçoit de la même façon.

## Lire seulement certaines colonnes

Quand la déclaration a `selectable(…)` ([Déclarer](/fr/declare#choisir-les-colonnes)), le client demande des colonnes avec `fields=id,freight`. Le `findAll` de Spring Data lit des entités entières : l'application écrit donc une petite requête qui rend un `Tuple` et prend trois choses à la bibliothèque : `query.selections(root)` (les colonnes), `query.where()` et `query.orders(root, cb)` (tous les tris de l'URL, ceux à toi aussi).

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class OrderColumnsController {

    private final EntityManager entityManager;

    OrderColumnsController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @GetMapping("/orders/columns")
    List<Map<String, Object>> columns(JpaParsedQuery<Order> query, Pageable pageable) {
        if (query.fields().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields is required");
        }
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        cq.select(cb.tuple(query.selections(root)))
                .where(query.where().toPredicate(root, cq, cb))
                .orderBy(query.orders(root, cb));
        return entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList()
                .stream()
                .map(OrderColumnsController::row)
                .toList();
    }

    private static Map<String, Object> row(Tuple tuple) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            row.put(element.getAlias(), tuple.get(element.getAlias()));
        }
        return row;
    }
}
```

`GET /orders/columns?fields=id,freight,status&sort=-order_date&paginate=1` répond `[{"id": 12, "freight": 70.0, "status": "NEW"}]` : les clés sont les noms de l'URL, dans l'ordre de l'URL. Les filtres, les tris et la page s'appliquent aussi à des colonnes qui ne sont pas sélectionnées.

- Seules les colonnes sélectionnées sont lues : le SQL est `select o1_0.id, o1_0.freight … from orders o1_0`, sans les autres colonnes de l'entité.
- `include` ne charge rien ici : la requête rend des colonnes, pas des entités. Il dit quelles relations peuvent ajouter des colonnes : `GET /orders/columns?include=customer&fields=id,freight&fields[customer]=id,company_name&sort=-order_date&paginate=2` répond

```json
[{"id": 12, "freight": 70.0, "customer.id": "BONAP", "customer.company_name": "Bon app'"},
 {"id": 11, "freight": 5.0, "customer.id": "ALFKI", "customer.company_name": "Alfreds Futterkiste"}]
```

- La relation est jointe une seule fois, dans la même requête, et un tri sur la même relation réutilise cette jointure. Les colonnes d'une relation s'appellent `relation.champ` ; l'application peut les ranger dans sa propre réponse.
- Une colonne sans valeur est `null` dans le `Tuple`. L'application d'exemple l'omet de ses réponses à cause de `spring.jackson.default-property-inclusion=non_null`.
- Le total d'une page est une requête de comptage à toi, avec `query.where()` comme pour toute autre requête.

## Sommes et regroupements : une méthode à toi

Spring Data ne sait pas regrouper des lignes. Quand tu veux une somme par client, un compte par pays ou n'importe quel `group by`, tu écris la méthode toi-même et tu lui donnes `query.where()`. Les filtres de l'URL s'appliquent alors à ton regroupement.

L'exemple ci-dessous rend le total du port de chaque client, pour les commandes que l'URL sélectionne. Il tient en quatre petits fichiers.

**1. La méthode voulue.** Tu choisis son type de retour ; ici une `Map` de l'identifiant du client vers le total.

```java
package com.example.northwind.order;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

interface FreightTotals {

    Map<String, BigDecimal> freightByCustomer(Specification<Order> where);
}
```

**2. Son corps.** La classe porte le nom de l'interface suivi de `Impl` : Spring Data la trouve grâce à ce nom. Elle parle à JPA par l'`EntityManager` et applique la `Specification` avec `toPredicate`.

```java
package com.example.northwind.order;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.data.jpa.domain.Specification;

class FreightTotalsImpl implements FreightTotals {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Map<String, BigDecimal> freightByCustomer(Specification<Order> where) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        cq.multiselect(root.get("customer").get("id").alias("customer"), cb.sum(root.<BigDecimal>get("freight")).alias("total"))
                .where(where.toPredicate(root, cq, cb))
                .groupBy(root.get("customer").get("id"));
        Map<String, BigDecimal> totals = new TreeMap<>();
        for (Tuple row : entityManager.createQuery(cq).getResultList()) {
            totals.put(row.get("customer", String.class), row.get("total", BigDecimal.class));
        }
        return totals;
    }
}
```

**3. Le dépôt** reçoit la méthode en plus des siennes.

```java
interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order>, FreightTotals {}
```

**4. Le contrôleur** l'appelle directement, comme n'importe quelle méthode de dépôt. `orders` est l'`OrderRepository` injecté.

```java
@GetMapping("/orders/freight-by-customer")
Map<String, BigDecimal> freightByCustomer(JpaParsedQuery<Order> query) {
    return orders.freightByCustomer(query.where());
}
```

Ce que répondent les données de Northwind :

| URL | Réponse |
|---|---|
| `/orders/freight-by-customer?filter[status]=SHIPPED` | `{ALFKI=95.48, BONAP=12.5, ERNSH=140.0, FRUIT=67.3, HANAR=33.1}` |
| `/orders/freight-by-customer` | `{ALFKI=95.48, BONAP=91.25, ERNSH=140.0, FRUIT=87.29, HANAR=33.1}` (BONAP compte aussi ses commandes non expédiées) |
| `/orders/freight-by-customer?filter[debtor]=1` | 400 : `debtor` n'est pas déclaré, et ta méthode n'est jamais appelée |

À savoir :

- La bibliothèque n'appelle jamais ta méthode. Elle te donne seulement `query.where()` et `query.sort()`.
- Ta méthode rend une `Map`, pas des entités : `include` n'a donc aucun effet dessus. Le tri et la page ne sont pas appliqués pour toi non plus.

### Les autres manières, et un piège

Deux autres formes ont été essayées sur PostgreSQL. Les deux fonctionnent dans leurs limites :

- Une méthode `default` dans l'interface du dépôt, qui appelle `findAll(where)` et additionne en Java, donne les mêmes totaux. Elle charge toutes les lignes sélectionnées : elle convient aux petits résultats.
- Un `@Query` dont la condition est écrite dans la requête (`where o.status = :status`) regroupe dans la base, mais les filtres de l'URL ne l'atteignent pas.

Ne passe pas une `Specification` en paramètre d'une méthode `@Query`. Spring Data l'accepte sans la moindre erreur et l'ignore : avec `filter[status]=SHIPPED`, les totaux de BONAP et de FRUIT sont sortis à `91.25` et `87.29`, soit les totaux de toutes leurs commandes.
