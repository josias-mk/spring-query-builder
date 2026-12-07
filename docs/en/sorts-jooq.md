# Sorts with jOOQ

What the client writes in `sort` is explained in [Sorts](/en/sorts).

## The code of this page

The declaration starts from a table, and paths follow its columns and foreign keys: `customer.company_name` goes through the foreign key `customer_id` of the order, then through the `company_name` column of the customer.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderSorts {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        return QueryDeclaration.of(Jooq.model(orders))
                // allows sort=freight, sort=order_date, and sort=company (the company name of the customer)
                .sortables(
                        bind("freight"),
                        bind("order_date"),
                        bind("company", "customer.company_name"))
                // the sort when the URL has none: the newest first
                .defaultSort("-order_date")
                .build();
    }
}
```

The repository, the controller and the execution are those of [Getting started with jOOQ](/en/start-jooq). `query.orders()` returns the sort: the client's, then the primary key of the table, so that a row never appears on two pages.

## The sort and the primary key

The primary key is the one jOOQ reads in the table. If your query groups the rows (`group by`) and uses `query.orders()`, that sort contains the primary key too, which has no place in a `group by`. In that case, write your own order.

## Your own sort: `custom`

A sort of yours receives the table and the direction, and returns a jOOQ `SortField`:

```java
package com.example.northwind.customer;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;

class CustomerSorts {

    static QueryDeclaration<Record, Query<Record>> customers(Table<Record> customers) {
        return QueryDeclaration.of(Jooq.model(customers))
                .sortables(
                        bind("company_name"),
                        // your own sort: sort=name_length, or sort=-name_length when ascending is false
                        custom("name_length", (table, ascending) -> ascending
                                ? DSL.length(table.field("company_name", String.class)).asc()
                                : DSL.length(table.field("company_name", String.class)).desc()))
                .build();
    }
}
```

`table` is the table of the customers, and `ascending` is `true` for `sort=name_length` and `false` for `sort=-name_length`. `GET /customers?sort=name_length` returns `BONAP`, `ERNSH`, `HANAR`, `FRUIT`, then `ALFKI`. A sort written for JPA does not compile in a jOOQ declaration.
