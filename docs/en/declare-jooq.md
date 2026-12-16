# Declaration with jOOQ

What does not depend on the tool is in [Declaration](/en/declare).

## The code of this page

The declaration starts from a jOOQ table: `QueryDeclaration.of(Jooq.model(table))`. It has the parts described in [Declaration](/en/declare): `filterables`, `sortables`, `includables`, `selectables`, and the same settings.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jooq.Jooq.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderQueries {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        // the paths follow the columns and foreign keys of the table orders
        return QueryDeclaration.of(Jooq.model(orders))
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

The table can come from jOOQ's code generator or from `DSLContext.meta()`. Paths rely on the columns and the foreign keys of the table. To find the tables that point to it, the schema is needed; without a schema, give them: `Jooq.model(table, tables)`.

## Write a path

A path starts from the declared table:

- a column is written by its name: `company_name`, or `companyName`;
- a relation to one row is written by the name of its foreign key column without `_id`: the column `customer_id` of `orders` gives `customer`;
- a relation to several rows is written by the name of the table that points to this one: from `orders`, `order_details`.

`order_details.product.name` starts from an order, goes through its lines, then through the product of each line. A link table is crossed like the others: `customer_customer_demo.customer_type.id`.

A relation to one row whose foreign key has several columns is not recognised: the path is refused at startup. A path that does not exist is refused the same way, with a message that names the table and the name not found.

## A named declaration

A declaration needs no name: it takes the name of its table. A name is for two declarations of the same table, as with JPA: `@Declaration("staff")` on the method, and the same name on the controller parameter.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Table;

class OrderRepository {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderRepository(DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration
    QueryDeclaration<Record, Query<Record>> declaration() {
        return QueryDeclaration.of(Jooq.model(orders))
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

The repository is a class of yours, not an interface: `declaration()` therefore has no `default`. The method may be in any bean of the application. The controller is in [Getting started with jOOQ](/en/start-jooq).

## What does not exist with jOOQ

- No check against the JPA model: jOOQ reads the table directly, and a wrong path is refused when the declaration is built.
- No Spring Data repository: `declaration()` is a method of your class.
