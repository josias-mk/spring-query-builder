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

Si deux lignes ont la même valeur pour la clé de tri, leur ordre entre deux pages n'est pas défini : ajoute une clé unique en dernier, par exemple `defaultSort("-order_date", "id")` avec `sortable(bind("id"))`.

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
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class OrderColumnsController {

    private final EntityManager entityManager;

    OrderColumnsController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    @GetMapping("/orders/columns")
    List<Map<String, Object>> columns(JpaParsedQuery<Order> query, Pageable pageable) {
        if (query.fields().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields is required");
        }
        return query.withHibernateFilters(entityManager, () -> read(query, pageable));
    }

    private List<Map<String, Object>> read(JpaParsedQuery<Order> query, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>(query.selections(root));
        selections.addAll(query.computedSelections(root, cq, cb));
        cq.select(cb.tuple(selections))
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

## Ajouter des calculs

Quand la déclaration a des calculs ([Déclarer](/fr/declare#les-calculs)), `include=details_count,quantity_total` les ajoute à chaque ligne. `query.computedSelections(root, cq, cb)` donne leurs sélections JPA, et le contrôleur ci-dessus les ajoute à côté des colonnes (les deux lignes qui construisent `selections`). `GET /orders/columns?fields=id&include=details_count,quantity_total&sort=order_date&paginate=3` répond

```json
[{"id": 1, "details_count": 2, "quantity_total": 14},
 {"id": 2, "details_count": 3, "quantity_total": 31},
 {"id": 3, "details_count": 1, "quantity_total": 5}]
```

- Un calcul est une expression de plus de la même requête : une seule requête SQL lit les colonnes et les calculs ensemble, avec les filtres, le tri et la page comme d'habitude. Un tri ou un filtre sur un calcul, c'est l'application qui l'écrit avec la sélection : `cb.desc((Expression<?>) selection)`.
- `include=details_count` ne charge aucune relation, et `where()` n'ajoute aucun chargement pour lui. Avec `include=details,details_count` dans une requête d'entités (`findAll(query.where(), …)`), `details` est chargée et le calcul n'est simplement pas lu.
- Sur un ensemble vide, `count` vaut 0 et `exists` faux, et `sum`, `min`, `max` et `avg` valent `null` (omis de la réponse de l'exemple, comme tout `null`).
- Un filtre de la session Hibernate (`@Filter`) posé sur la relation restreint aussi le calcul. Avec `minQuantity=10` activé, la commande 1 a deux lignes en base, sa liste chargée en contient une et `details_count` vaut 1.
- Une liste chargée par jointure et une page dans la même requête donnent une page fausse (une ligne par rangée, donc une commande deux fois) : lis les calculs d'une liste comme ci-dessous.

### Les calculs des éléments d'une relation

`orders.details_count` est un calcul de chaque commande d'un client. La page de clients vient d'abord, puis les commandes de ces clients dans une seconde requête, avec leurs calculs : `query.computedRelations()` liste les relations dont on demande les calculs, et `query.computedSelections(relation, root, cq, cb)` donne les sélections pour la racine de cette seconde requête. La page garde sa taille quel que soit le nombre de commandes, parce que les commandes sont lues à part. Deux requêtes en tout, trois avec un niveau de plus.

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CustomerOrdersController {

    private final EntityManager entityManager;

    CustomerOrdersController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @GetMapping("/customers/with-orders")
    List<Map<String, Object>> withOrders(JpaParsedQuery<Customer> query, Pageable pageable) {
        if (query.fields().stream().noneMatch(field -> field.name().equals("id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields must contain id");
        }
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Customer> root = cq.from(Customer.class);
        cq.select(cb.tuple(query.selections(root)))
                .where(query.where().toPredicate(root, cq, cb))
                .orderBy(query.orders(root, cb));
        List<Tuple> customers = entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();
        boolean withOrders = query.includes().stream().anyMatch(include -> include.name().equals("orders"));
        Map<String, List<Map<String, Object>>> orders =
                withOrders ? ordersOf(query, customers.stream().map(row -> row.get("id", String.class)).toList()) : Map.of();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Tuple customer : customers) {
            Map<String, Object> row = row(customer, null);
            if (withOrders) {
                row.put("orders", orders.getOrDefault(customer.get("id", String.class), List.of()));
            }
            rows.add(row);
        }
        return rows;
    }

    private Map<String, List<Map<String, Object>>> ordersOf(JpaParsedQuery<Customer> query, List<String> customerIds) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> order = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(order.get("customer").get("id").alias("customer_id"));
        selections.add(order.get("id").alias("id"));
        for (ComputedRelation relation : query.computedRelations()) {
            if (relation.relation().equals("orders")) {
                selections.addAll(query.computedSelections(relation, order, cq, cb));
            }
        }
        cq.select(cb.tuple(selections))
                .where(order.get("customer").get("id").in(customerIds))
                .orderBy(cb.asc(order.get("id")));
        Map<String, List<Map<String, Object>>> byCustomer = new LinkedHashMap<>();
        for (Tuple tuple : entityManager.createQuery(cq).getResultList()) {
            byCustomer
                    .computeIfAbsent(tuple.get("customer_id", String.class), id -> new ArrayList<>())
                    .add(row(tuple, "customer_id"));
        }
        return byCustomer;
    }

    private static Map<String, Object> row(Tuple tuple, String skipped) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            if (!element.getAlias().equals(skipped)) {
                row.put(element.getAlias(), tuple.get(element.getAlias()));
            }
        }
        return row;
    }
}
```

`GET /customers/with-orders?fields=id,company_name&include=orders,orders.details_count` répond, pour le client ALFKI, les commandes 1, 2 et 11 avec `details_count` 2, 3 et 2 :

```json
{"id": "ALFKI", "company_name": "Alfreds Futterkiste",
 "orders": [{"id": 1, "details_count": 2},
            {"id": 2, "details_count": 3},
            {"id": 11, "details_count": 2}]}
```

- `include=orders` seul liste les commandes avec leur `id` et sans calcul. `orders.details_count` sans `orders` dans le même `include` est validé puis ignoré, comme `fields[customer]` sans `include=customer`.
- Un parent sans enfant a une liste vide : la seconde requête ne rend rien pour lui, et une liste de parents vide donne `where 1=0`, sans erreur.
- Un parent `null` dans une liste de clés est sans effet : un `null` dans un `in (…)` ne correspond à rien.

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
