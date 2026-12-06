# What the URL may ask with jOOQ

This page completes [What the URL may ask](/en/declare) with what is specific to jOOQ: the table, the paths, the named declaration, and reading by hand.

## The code of this page

The declaration starts from a jOOQ table: `UrlQuery.of(Jooq.model(table))`. The same parts exist as with JPA: `filterables`, `sortables`, `includables`, `selectables`, and the same settings.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderQueries {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        // the paths follow the columns and foreign keys of the table orders
        return UrlQuery.of(Jooq.model(orders))
                // allows filter[status], filter[country] (through the customer) and filter[product] (through the lines and their product)
                .filterables(
                        bind("status"),
                        bind("country", "customer.country"),
                        bind("product", "order_details.product.name"))
                // allows sort=order_date and sort=company (the company name of the customer)
                .sortables(
                        bind("order_date"),
                        bind("company", "customer.company_name"))
                // allows include=details (the lines of the order) and include=details_count (their number)
                .includables(
                        bind("details", "order_details"),
                        includable.count("details_count", "order_details"))
                // the sort when the URL has none: the newest first
                .defaultSort("-order_date")
                .build();
    }
}
```

The table can come from jOOQ's code generator or from `DSLContext.meta()`. The library reads its columns and its foreign keys. It needs the schema of the table to find the tables that point to it; without a schema, give them: `Jooq.model(table, tables)`.

## Write a path

A path starts from the declared table:

- a column is written by its name: `company_name`, or `companyName`;
- a relation to one row is written by the name of its foreign key column without `_id`: the column `customer_id` of `orders` gives `customer`;
- a relation to several rows is written by the name of the table that points to this one: from `orders`, `order_details`.

`order_details.product.name` starts from an order, goes through its lines, then through the product of each line. A link table is crossed like the others: `customer_customer_demo.customer_type.id`.

A relation to one row whose foreign key has several columns is not recognised: the path is refused at startup. A path that does not exist is refused the same way, with a message that names the table and the name not found.

## A named declaration

With jOOQ, every table gives the same `Record` type: give each declaration a name, with `@Declaration("orders")` on the method, and the same name on the controller parameter.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Table;

class OrderRepository {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderRepository(DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration("orders")
    UrlQueryDeclaration<Record> urlQuery() {
        return UrlQuery.of(Jooq.model(orders))
                // allows filter[status]=SHIPPED and filter[country]=France
                .filterables(bind("status"), bind("country", "customer.country"))
                // allows sort=order_date and sort=-order_date
                .sortables(bind("order_date"))
                // allows include=customer
                .includables(bind("customer"))
                .build();
    }
}
```

The repository is a class of yours, not an interface: `urlQuery()` therefore has no `default`. The method may be in any bean of the application. The controller is in [Getting started with jOOQ](/en/start-jooq).

## Without Spring MVC

Outside a controller, you read the parameters yourself with `read(…)`, which takes a map: each name with its list of values.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import io.github.mkjosias.querybuilder.jooq.Translator;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;
import org.springframework.stereotype.Component;

@Component
class ShippedOrdersReport {

    private final DSLContext dsl;
    private final Table<Record> orders;
    private final UrlQueryDeclaration<Record> urlQuery;

    @SuppressWarnings("unchecked")
    ShippedOrdersReport(DSLContext dsl) {
        this.dsl = dsl;
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
        // built once: a declaration does not change
        this.urlQuery = UrlQuery.of(Jooq.model(orders))
                .filterables(bind("status"))
                .sortables(bind("order_date"))
                .build();
    }

    Result<Record> shipped() {
        // no HTTP request here: the parameters of the URL are written in code
        ParsedQuery<Record> query = urlQuery.read(Map.of(
                "filter[status]", List.of("SHIPPED"),
                "sort", List.of("-order_date")));
        Translator<Record> translator = Translator.of(query);
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(20).fetch();
    }
}
```

`read` checks and rejects exactly as for an HTTP call: `filter[debtor]` is not declared in this class, so `Map.of("filter[debtor]", List.of("1"))` would be rejected with a 400 error.

## What does not exist with jOOQ

- No check against the JPA model: jOOQ reads the table directly, and a wrong path is refused when the declaration is built.
- No Spring Data repository: `urlQuery()` is a method of your class.
