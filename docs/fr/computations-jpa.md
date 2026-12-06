# Calculs avec JPA

Cette page complète [Calculs](/fr/computations) avec ce qui est propre à Spring Data JPA : le code, la requête JPA à toi, un calcul limité par `where`, un calcul à toi, et Hibernate.

## Le code de cette page

Le dépôt déclare les calculs dans `includables`, à côté des relations :

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.includable;

import io.github.mkjosias.querybuilder.jpa.JpaComputedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default UrlQueryDeclaration<Order> urlQuery() {
        // the lines of 10 items or more: used by has_big_line below
        PredicateSpecification<OrderDetail> bigLine =
                (line, cb) -> cb.greaterThanOrEqualTo(line.<Integer>get("quantity"), 10);
        // your own computation: open if the order has no shipped date, shipped otherwise
        JpaComputedQuery<Order> state = (order, context) -> context.builder().<String>selectCase()
                .when(context.builder().isNull(order.get("shippedDate")), "open")
                .otherwise("shipped");
        return UrlQuery.of(Jpa.model(Order.class))
                .sortables(
                        bind("order_date"))
                // computed values: include=details_count asks for the number of lines of each order
                .includables(
                        bind("details"),
                        includable.count("details_count", "details"),
                        includable.sum("quantity_total", "details.quantity"),
                        includable.max("max_price", "details.unitPrice"),
                        // true if the order has at least one line that passes bigLine
                        includable.exists("has_big_line", "details").where(bigLine),
                        includable.custom("state", state))
                // the columns the client may choose with fields
                .selectables(
                        bind("id"),
                        bind("order_date"))
                .build();
    }
}
```

Le contrôleur et le dépôt sont `OrderColumnsController` et `OrderColumnsRepository` de la page [Colonnes](/fr/columns-jpa), sans rien changer. La ligne `Translator.of(query).computedSelections(root, cq, cb)` du dépôt ajoute les calculs demandés à côté des colonnes, dans la même requête SQL.

Sans `fields`, les calculs viennent après toutes les colonnes de `selectables`. Ici, le dépôt déclare `id` et `order_date` ; `GET /orders/columns?include=details_count&sort=order_date&size=2` répond :

```json
[{"id":1,"order_date":"2026-01-10","details_count":2},{"id":2,"order_date":"2026-02-05","details_count":3}]
```

## Pourquoi une requête JPA à toi

Un calcul n'est pas un champ de l'entité `Order`. Une entité ne peut donc pas le porter, et `findAll` de Spring Data ne le lit pas. Sur la route `/orders` de [Démarrer](/fr/start-jpa), `include=details_count` est accepté mais n'a aucun effet : la réponse ne change pas. Les calculs se lisent avec une requête JPA qui rend des `Tuple`, comme les colonnes.

Pour la même raison, un calcul ne charge aucune relation. `fields=id&include=details,details_count` sur `/orders/columns` rend seulement `id` et `details_count` : les lignes ne sont pas chargées, car la requête rend des colonnes.

## Compter seulement certaines lignes : `where`

`.where(condition)` limite le calcul aux éléments qui respectent la condition. Dans le code de cette page, `has_big_line` dit si la commande a au moins une ligne de 10 articles ou plus.

```
GET /orders/columns?fields=id&include=max_price,has_big_line&sort=order_date&size=3
```

```json
[{"id":1,"max_price":31.00,"has_big_line":true},{"id":2,"max_price":62.50,"has_big_line":true},{"id":3,"max_price":10.00,"has_big_line":false}]
```

La commande 3 a une seule ligne, de 5 articles : elle n'a pas de grosse ligne.

La condition est une `PredicateSpecification<OrderDetail>` de Spring Data : une fonction qui reçoit la ligne comptée (`line`) et le `CriteriaBuilder` de JPA (`cb`), et rend la condition JPA. Elle peut aussi tester le type d'une entité qui a des sous-entités, avec `type()`.

`where` crée un nouveau calcul. Le calcul sur lequel tu l'appelles ne change pas : tu peux en tirer plusieurs variantes.

## Un calcul à toi : `includable.custom`

Pour une valeur qui n'est ni un compte ni une somme, tu écris l'expression JPA toi-même. Dans le code de cette page, `state` vaut `"open"` quand la commande n'a pas de date d'expédition, et `"shipped"` sinon :

```
GET /orders/columns?fields=id,order_date&include=state&sort=order_date&size=5
```

```json
[{"id":1,"order_date":"2026-01-10","state":"shipped"},{"id":2,"order_date":"2026-02-05","state":"shipped"},{"id":3,"order_date":"2026-02-20","state":"shipped"},{"id":4,"order_date":"2026-03-03","state":"open"},{"id":5,"order_date":"2026-03-15","state":"shipped"}]
```

Le calcul est une `JpaComputedQuery<Order>` : une fonction qui reçoit la commande (`order`) et un `context`. `context.builder()` est le `CriteriaBuilder` de JPA. `context.query()` est la requête JPA en cours, si tu as besoin d'y écrire une sous-requête. La fonction rend n'importe quelle expression JPA.

## Trier ou filtrer sur un calcul

La bibliothèque ne trie pas et ne filtre pas sur un calcul. C'est ta requête JPA qui le fait, avec l'expression rendue par `Translator.of(query).computedSelections(…)`. Par exemple, pour trier par nombre de lignes décroissant : `cb.desc((Expression<?>) selection)`.

## Les calculs et Hibernate

- Un filtre de session Hibernate (`@Filter`) posé sur la relation limite aussi le calcul, comme `@SQLRestriction` et `@SoftDelete`. Voir [Allumer un filtre Hibernate](/fr/hibernate-filter).
