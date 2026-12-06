# Computations with jOOQ

This page completes [Computations](/en/computations) with what is specific to jOOQ: the code, the condition of `where`, and your own computation.

## The code of this page

Computations are declared with `includable`, imported from `Jooq`. Paths follow tables and columns: `order_details.quantity` adds up the `quantity` column of the lines of the order.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderComputations {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        return UrlQuery.of(Jooq.model(orders))
                // allows sort=order_date, because the example URL writes it
                .sortables(bind("order_date"))
                // computed values: include=details_count asks for the number of lines of each order
                .includables(
                        includable.count("details_count", "order_details"),
                        includable.sum("quantity_total", "order_details.quantity"))
                .build();
    }
}
```

`GET /orders?include=details_count,quantity_total&sort=order_date` returns, for the first three orders, 2 lines and 14 items, 3 lines and 31 items, 1 line and 5 items. `Translator.of(query).columns()` adds these two values to the query: you read them in the row jOOQ returns, under the name the client wrote, with `row.get("details_count", Integer.class)`.

## Count only some rows: `where`

`where(…)` receives the table of the counted rows (`line`) and returns a jOOQ `Condition`:

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderBigLines {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        return UrlQuery.of(Jooq.model(orders))
                // include=big_lines: the number of lines of 10 items or more of each order
                .includables(
                        includable.count("big_lines", "order_details")
                                .where(line -> line.field("quantity", Integer.class).ge(10)))
                .build();
    }
}
```

`big_lines` counts, for each order, its lines of 10 items or more. `where` creates a new computation: the one you call it on does not change.

## A computation of your own: `includable.custom`

For a value that is neither a count nor a sum, you write the jOOQ expression yourself. It receives the table of the order (`table`) and a `context`, and returns a jOOQ `Field`:

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import java.math.BigDecimal;
import org.jooq.Record;
import org.jooq.Table;

class OrderDoubleFreight {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        return UrlQuery.of(Jooq.model(orders))
                // include=double_freight: the freight of the order, times 2
                .includables(
                        includable.custom("double_freight",
                                (table, context) -> table.field("freight", BigDecimal.class).mul(2)))
                .build();
    }
}
```

## Sort or filter on a computation

The library does not sort or filter on a computation: your query does.

## What does not exist with jOOQ

- The condition of `where` is a jOOQ `Condition`, not a Spring Data `PredicateSpecification`.
- The computation of your own receives no `CriteriaBuilder`: it writes a jOOQ expression.
- A computation written for JPA does not compile in a jOOQ declaration.
