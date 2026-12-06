# Computations of a relation with jOOQ

This page completes [Computations of a relation](/en/computations-relations) with what is specific to jOOQ: the code, and the fact that the orders need no second query.

## The code of this page

The relation is declared with `bind`, then its computations with the second form of `includables`. From the customers, the relation to their orders is written by the name of the table that points to them: `orders`.

```java
package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class CustomerComputations {

    static UrlQueryDeclaration<Record> customers(Table<Record> customers) {
        return UrlQuery.of(Jooq.model(customers))
                // allows sort=company_name, because the example URL writes it
                .sortables(bind("company_name"))
                // allows include=orders
                .includables(bind("orders"))
                // allows include=orders.details_count and orders.max_price, computed for each order
                .includables("orders",
                        includable.count("details_count", "order_details"),
                        includable.max("max_price", "order_details.unit_price"))
                .build();
    }
}
```

`GET /customers?include=orders,orders.details_count&sort=company_name` returns, for "100% Fruit_Market", its orders 7, 8 and 9 with 2, 2 and 3 lines.

## A single query

With JPA, the orders are read in a second query. With jOOQ, `Translator.of(query).columns()` already returns an `orders` column: its rows are the orders of the customer, with the requested computation in each. You read this column in the row of the customer, with `row.get("orders", Result.class)`, without a second call to the database.

## What is refused in `urlQuery()`

The same mistakes are refused: computations under a relation that `includables` does not declare, and something other than a computation under a relation.
