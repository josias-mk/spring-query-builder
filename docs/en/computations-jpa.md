# Computations with JPA

This page completes [Computations](/en/computations) with what is specific to Spring Data JPA: the code, the JPA query of your own, a computation limited by `where`, a computation of your own, and Hibernate.

## The code of this page

The repository declares the computations in `includables`, next to the relations:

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

The controller and the repository are `OrderColumnsController` and `OrderColumnsRepository` of the [Columns](/en/columns-jpa) page, unchanged. The line `Translator.of(query).computedSelections(root, cq, cb)` of the repository adds the requested computations next to the columns, in the same SQL query.

Without `fields`, the computations come after every column of `selectables`. Here, the repository declares `id` and `order_date`; `GET /orders/columns?include=details_count&sort=order_date&size=2` answers:

```json
[{"id":1,"order_date":"2026-01-10","details_count":2},{"id":2,"order_date":"2026-02-05","details_count":3}]
```

## Why a JPA query of your own

A computation is not a field of the `Order` entity. So an entity cannot carry it, and the Spring Data `findAll` does not read it. On the `/orders` route of [Getting started](/en/start-jpa), `include=details_count` is accepted but has no effect: the response does not change. Computations are read with a JPA query that returns `Tuple`s, like columns.

For the same reason, a computation loads no relation. `fields=id&include=details,details_count` on `/orders/columns` returns only `id` and `details_count`: the lines are not loaded, because the query returns columns.

## Count only some rows: `where`

`.where(condition)` limits the computation to the elements that meet the condition. In the code of this page, `has_big_line` says whether the order has at least one line of 10 items or more.

```
GET /orders/columns?fields=id&include=max_price,has_big_line&sort=order_date&size=3
```

```json
[{"id":1,"max_price":31.00,"has_big_line":true},{"id":2,"max_price":62.50,"has_big_line":true},{"id":3,"max_price":10.00,"has_big_line":false}]
```

Order 3 has a single line, of 5 items: it has no big line.

The condition is a Spring Data `PredicateSpecification<OrderDetail>`: a function that receives the counted line (`line`) and the JPA `CriteriaBuilder` (`cb`), and returns the JPA condition. It may also test the type of an entity that has sub-entities, with `type()`.

`where` creates a new computation. The computation you call it on does not change: you may draw several variants from it.

## Your own computation: `includable.custom`

For a value that is neither a count nor a sum, you write the JPA expression yourself. In the code of this page, `state` is `"open"` when the order has no shipping date, and `"shipped"` otherwise:

```
GET /orders/columns?fields=id,order_date&include=state&sort=order_date&size=5
```

```json
[{"id":1,"order_date":"2026-01-10","state":"shipped"},{"id":2,"order_date":"2026-02-05","state":"shipped"},{"id":3,"order_date":"2026-02-20","state":"shipped"},{"id":4,"order_date":"2026-03-03","state":"open"},{"id":5,"order_date":"2026-03-15","state":"shipped"}]
```

The computation is a `JpaComputedQuery<Order>`: a function that receives the order (`order`) and a `context`. `context.builder()` is the JPA `CriteriaBuilder`. `context.query()` is the current JPA query, if you need to write a subquery in it. The function returns any JPA expression.

## Sort or filter on a computation

The library neither sorts nor filters on a computation. Your JPA query does it, with the expression returned by `Translator.of(query).computedSelections(…)`. For example, to sort by number of lines, largest first: `cb.desc((Expression<?>) selection)`.

## Computations and Hibernate

- A Hibernate session filter (`@Filter`) on the relation also limits the computation, as do `@SQLRestriction` and `@SoftDelete`. See [Turn on a Hibernate filter](/en/hibernate-filter).
