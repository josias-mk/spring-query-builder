# Execute with jOOQ: `columns()`, `filters()` and `orderBy()`

This page completes [Execute](/en/execute) with what is specific to jOOQ: the code of the query.

## The code of this page

jOOQ has no Spring Data repository with `findAll`. You write the query in a class of yours, with the three pieces of `Translator.of(query)`:

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jooq.Translator;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;

class OrderRepository {

    private final DSLContext dsl;
    private final Table<Record> orders;

    OrderRepository(DSLContext dsl, Table<Record> orders) {
        this.dsl = dsl;
        this.orders = orders;
    }

    Result<Record> findAll(ParsedQuery<Record> query, int size) {
        Translator<Record> translator = Translator.of(query);
        // columns = what to read, with the relations asked by include; filters = filters of the URL; orderBy = sort of the URL
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }
}
```

- `columns()`: the columns to read. Without `selectables`, all those of the table; with `selectables`, the declared columns, or those `fields` chooses. It adds the relations requested by `include` and the computations.
- `filters()`: the condition of all the filters.
- `orderBy()`: the requested sort, then the primary key.

`.from(…)` stays yours: a join of yours, a `limit`, an `offset`, a `fetchOne` go in as in any jOOQ query.

## Add a condition of your own

`filters()` is a jOOQ `Condition`: you add yours with `and`, in a second method of the same `OrderRepository`.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jooq.Translator;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;

class OrderRepository {

    private final DSLContext dsl;
    private final Table<Record> orders;

    OrderRepository(DSLContext dsl, Table<Record> orders) {
        this.dsl = dsl;
        this.orders = orders;
    }

    Result<Record> findAll(ParsedQuery<Record> query, int size) {
        Translator<Record> translator = Translator.of(query);
        // columns = what to read, with the relations asked by include; filters = filters of the URL; orderBy = sort of the URL
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }

    Result<Record> findOpen(ParsedQuery<Record> query, int size) {
        Translator<Record> translator = Translator.of(query);
        // your own condition, added to the filters of the URL: the client cannot remove it
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters().and(orders.field("status", String.class).ne("CANCELLED")))
                .orderBy(translator.orderBy()).limit(size).fetch();
    }
}
```

The client cannot remove your condition: it does not come from the URL.

## One row, a count

For a single row, replace `fetch()` with `fetchOne()` and add the condition on the identifier. For a count, `dsl.fetchCount(orders, translator.filters())` counts the rows without reading them.

## When `include` loads

A relation requested by `include` is a column of the query, filled with `multiset`: it is read with the row, in a single call to the database (see [Relations with jOOQ](/en/relations-jooq)).

## The page and its size

The library does not read the page: you write `limit` and `offset` yourself, from the parameters your API accepts.
