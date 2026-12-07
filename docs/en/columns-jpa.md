# Columns with JPA

What the client writes in `fields` is explained in [Columns](/en/columns).

## Why a separate route

The Spring Data `findAll` method always returns whole entities. It cannot read only three columns. So the `/orders` route of [Getting started](/en/start-jpa) ignores `fields`: `GET /orders?fields=id` returns the same fields as before. It still checks the parameter: `fields=garbage` gives a 400 error there.

To read only some columns, you write a JPA query of your own, in a separate route. This query receives, in `query`, the requested columns, the condition and the order.

## The code of this page

The repository says which columns the client may ask for, in `selectables`:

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

The controller passes the read URL to a repository:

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

The repository writes the JPA query, in a read-only transaction:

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

What each part does:

- `cb.createTupleQuery()` prepares a JPA query that returns `Tuple`s. A `Tuple` is a result row that holds only the chosen columns, instead of an entity.
- `query.selects(root)` gives the columns the client asked for in `fields`, each named as in the URL. Without `fields`, it gives every column of `selectables`.
- `query.computedSelections(root, cq, cb)` gives the computed values asked for in `include`. They are explained in [Computations](/en/computations). Without them, this line adds nothing.
- `query.specification().toPredicate(root, cq, cb)` turns the condition of the URL into a JPA condition, for your query. On a query that returns `Tuple`s, the `Specification` loads no relation and puts no order: the next line orders.
- `query.orders(root, cb)` gives the order of `sort`, including [your own sorts](/en/sorts#your-own-sort-custom).
- `row` puts each `Tuple` in a `Map`, whose keys are the URL names.

If you need only the `where`, the `order by` and the columns of `fields`, `query.applyOn(cq, root, cb)` puts them in a single call. This repository writes the lines by hand because it also adds the computations of `include`, which `applyOn` does not put.

## What counts as a column

A column is a field that JPA stores in a column of the entity, whatever its type: a text, a number, a date, an enum, a `Duration`, a converted value, a JSON column… A field of an object stored in the entity is a column too: `bind("country", "address.country")` lets the client write `fields=id,country`. A relation (`customer`), a to-many relation (`details`), the object stored in the entity as a whole (`address`) or a path through a relation (`customer.companyName`) cannot be in `selectables`. To read a column of the customer, use [the columns of a relation](/en/columns#the-columns-of-a-relation-fields-relation). These mistakes, like a column written twice, are [errors in `declaration()`](/en/filters#an-error-in-declaration).

## The total for a page

This repository returns the rows of the page, without the total number of rows. If your API must give this total, write a second JPA query that counts the rows, with the same condition `query.specification()`.

