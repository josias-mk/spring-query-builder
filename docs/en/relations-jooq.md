# Relations with jOOQ

This page completes [Relations](/en/relations) with what is specific to jOOQ: the code, how a relation is read, and what does not exist.

## The code of this page

The declaration starts from a table, and paths follow its columns and foreign keys: `order_details` is the table of the lines, `customer` is the foreign key `customer_id` without `_id`. The names the client writes (`customer`, `details`, `details_product`) are the same as with JPA.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderRepository {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderRepository(org.jooq.DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration("orders")
    UrlQueryDeclaration<Record> urlQuery() {
        return UrlQuery.of(Jooq.model(orders))
                // a dot goes through a foreign key: the lines of the order (order_details), their product, its category
                .filterables(
                        bind("product", "order_details.product.name"),
                        bind("category", "order_details.product.category.name"),
                        bind("quantity", "order_details.quantity"))
                // allows include=customer, include=details and include=details_product (the product of each line)
                .includables(
                        bind("customer"),
                        bind("details", "order_details"),
                        bind("details_product", "order_details.product"))
                .build();
    }
}
```

The repository, the controller and the execution are those of [Getting started with jOOQ](/en/start-jooq).

## How a relation is read

A relation requested by `include` is a column of the query, named like the relation in the path (`order_details`). It contains the rows of the relation, filled with jOOQ's `multiset`; a relation to one row contains at most one row. `Translator.of(query).columns()` adds these columns: you read them in the row jOOQ returns, with `row.get("order_details", Result.class)`.

`query.includes("customer")` says whether the client requested the relation, as with JPA: you use it to read a column only when it is present.

On MySQL, jOOQ sends the `multiset` as several SQL statements at once: the connection must allow `allowMultiQueries=true`. Without this option, a query with `include` fails.

## What does not exist with jOOQ

`@SQLRestriction`, `@SoftDelete` and `hibernateFilter` are Hibernate features. With jOOQ, a fixed condition on a relation is written in your query, after `Translator.of(query).filters()`.
