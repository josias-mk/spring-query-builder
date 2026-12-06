# A complete example with jOOQ

This page completes [A complete example](/en/example) with the same path written with jOOQ. It reuses the files of [Getting started with jOOQ](/en/start-jooq): the application, the controller, `OrderResponse` and the error handler. One file changes, the declaration of what the URL may ask, which adds the freight:

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Table;

class OrderQueries {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderQueries(DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration("orders")
    UrlQueryDeclaration<Record> urlQuery() {
        return UrlQuery.of(Jooq.model(orders))
                // what the client may write in filter[...]; only equality and gt are allowed on the freight
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("country", "customer.country"),
                        bind("freight").operators(GREATER_THAN))
                // what the client may write in sort
                .sortables(bind("order_date"), bind("freight"))
                // what the client may write in include
                .includables(bind("customer"))
                .build();
    }
}
```

The client opens the first page, of two orders, of the orders of French customers whose freight is above 20, newest first, with their customer:

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date
```

With a page of two rows (`limit(2)` in the repository query), the controller returns orders 12 and 8, each with its customer.

## What the API returns

| HTTP request | Response |
|---|---|
| `/orders?filter[status]=SHIPPED&filter[country]=France&sort=-order_date&include=customer` | orders 8, 7 and 3, each with its customer |
| `/orders?filter[country]=France` | the orders of French customers (the filter goes through the foreign key `customer`) |
| `/orders?filter[debtor]=57` | 400, unknown filter |
| `/orders?filter[freight][lt]=5` | 400, comparison not allowed for the freight |
| `/orders?include=media` | 400, relation missing from the declaration |
| `/orders?sort=created_at` | 400, sort missing from the declaration |
| `/orders?filter[order_date][gte]=yesterday` | 422 on `filter.order_date` |

The rejections are the same as with JPA: they come from the library, before the query.
