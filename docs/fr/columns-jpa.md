# Colonnes avec JPA

Ce que le client écrit dans `fields` est expliqué dans [Colonnes](/fr/columns).

## Pourquoi une route à part

La méthode `findAll` de Spring Data rend toujours des entités entières. Elle ne sait pas lire seulement trois colonnes. La route `/orders` de [Démarrer](/fr/start-jpa) ne tient donc pas compte de `fields` : `GET /orders?fields=id` rend les mêmes champs qu'avant. Elle vérifie quand même le paramètre : `fields=garbage` y donne une erreur 400.

Pour lire seulement certaines colonnes, tu écris une requête JPA à toi, dans une route à part. Cette requête reçoit, dans `query`, les colonnes demandées, la condition et l'ordre.

## Le code de cette page

Le dépôt dit quelles colonnes le client peut demander, dans `selectables` :

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        bind("status"))
                .sortables(
                        bind("order_date"))
                .includables(
                        bind("customer"),
                        bind("details"))
                // allows fields=id,order_date,...: the columns of the order the client may choose
                .selectables(
                        bind("id"),
                        bind("order_date"),
                        bind("shipped_date"),
                        bind("freight"),
                        bind("status"))
                // allows fields[customer]=id,company_name, with include=customer
                .selectables("customer",
                        bind("id"),
                        bind("company_name", "companyName"))
                .build();
    }
}
```

Le contrôleur passe l'URL lue à un dépôt :

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderColumnsController {

    private final OrderColumnsRepository columns;

    OrderColumnsController(OrderColumnsRepository columns) {
        this.columns = columns;
    }

    @GetMapping("/orders/columns")
    List<Map<String, Object>> columns(Query<Order> query, Pageable pageable) {
        return columns.read(query, pageable);
    }
}
```

Le dépôt écrit la requête JPA, dans une transaction en lecture seule :

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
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
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
class OrderColumnsRepository {

    private final EntityManager entityManager;

    OrderColumnsRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    List<Map<String, Object>> read(Query<Order> query, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        // the columns asked in fields (every column of selectables without fields)
        List<Selection<?>> selections = new ArrayList<>(query.selects(root));
        // the computations asked in include
        selections.addAll(query.computedSelections(root, cq, cb));
        // selections = what to read, where = filters of the URL, orders = sort of the URL
        cq.select(cb.tuple(selections))
                .where(query.specification().toPredicate(root, cq, cb))
                .orderBy(query.orders(root, cb));
        return entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList()
                .stream()
                .map(OrderColumnsRepository::row)
                .toList();
    }

    // turns an SQL row into a dictionary for the JSON: the name of each column, then its value
    private static Map<String, Object> row(Tuple tuple) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            row.put(element.getAlias(), tuple.get(element.getAlias()));
        }
        return row;
    }
}
```

Ce que fait chaque partie :

- `cb.createTupleQuery()` prépare une requête JPA qui rend des `Tuple`. Un `Tuple` est une ligne de résultat qui ne contient que les colonnes choisies, au lieu d'une entité.
- `query.selects(root)` donne les colonnes que le client a demandées dans `fields`, chacune nommée comme dans l'URL. Sans `fields`, elle donne toutes les colonnes de `selectables`.
- `query.computedSelections(root, cq, cb)` donne les valeurs calculées demandées dans `include`. Elles sont expliquées dans [Calculs](/fr/computations). Sans elles, cette ligne n'ajoute rien.
- `query.specification().toPredicate(root, cq, cb)` transforme la condition de l'URL en condition JPA, pour ta requête. Sur une requête qui rend des `Tuple`, la `Specification` ne charge aucune relation et ne pose pas d'ordre : c'est la ligne suivante qui ordonne.
- `query.orders(root, cb)` donne l'ordre de `sort`, y compris les [tris à toi](/fr/sorts#un-tri-a-toi-custom).
- `row` range chaque `Tuple` dans une `Map`, dont les clés sont les noms de l'URL.

Si tu n'as besoin que du `where`, de l'`order by` et des colonnes de `fields`, `query.applyOn(cq, root, cb)` les pose en un seul appel. Ce dépôt écrit les lignes à la main parce qu'il ajoute aussi les calculs de `include`, que `applyOn` ne pose pas.

## Ce qui compte comme colonne

Une colonne est un champ que JPA range dans une colonne de l'entité, quel que soit son type : un texte, un nombre, une date, une énumération, une `Duration`, une valeur convertie, une colonne JSON… Un champ d'un objet rangé dans l'entité est aussi une colonne : `bind("country", "address.country")` permet au client d'écrire `fields=id,country`. Une relation (`customer`), une relation multiple (`details`), l'objet rangé dans l'entité pris en entier (`address`) ou un chemin à travers une relation (`customer.companyName`) ne peuvent pas être dans `selectables`. Pour lire une colonne du client, utilise [les colonnes d'une relation](/fr/columns#les-colonnes-d-une-relation-fields-relation). Ces fautes, comme une colonne écrite deux fois, sont des [erreurs dans `declaration()`](/fr/filters#une-erreur-dans-declaration).

## Le total pour une page

Ce dépôt rend les lignes de la page, sans le nombre total de lignes. Si ton API doit donner ce total, écris une seconde requête JPA qui compte les lignes, avec la même condition `query.specification()`.

