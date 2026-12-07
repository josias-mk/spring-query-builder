# Execute with jOOQ: `selects()`, `filters()` and `orders()`

What the library gives you is explained in [Execute the query](/en/execute).

## The code of this page

jOOQ has no Spring Data repository with `findAll`. You write the query in a class of yours, with the three pieces of `query`, which is the `Query` of the jOOQ module: `query.selects()`, `query.filters()` and `query.orders()`:

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jooq.Query;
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

    Result<Record> findAll(Query<Record> query, int size) {
        // selects = what to read, with the relations asked by include; filters = filters of the URL; orders = sort of the URL
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }
}
```

- `selects()`: the columns to read. Without `selectables`, all those of the table; with `selectables`, the declared columns, or those `fields` chooses. It adds the relations requested by `include` and the computations.
- `filters()`: the condition of all the filters.
- `orders()`: the requested sort, then the primary key.

`.from(…)` stays yours: a join of yours, a `limit`, an `offset`, a `fetchOne` go in as in any jOOQ query. If you prefer to put the three pieces at once, `query.applyOn(dsl.selectQuery(orders))` adds the `select`, the `where` and the `order by` to the query that `selectQuery(orders)` already linked to the table.

## Add a condition of your own

`filters()` is a jOOQ `Condition`: you add yours with `and`, in a second method of the same `OrderRepository`.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jooq.Query;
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

    Result<Record> findAll(Query<Record> query, int size) {
        // selects = what to read, with the relations asked by include; filters = filters of the URL; orders = sort of the URL
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }

    Result<Record> findOpen(Query<Record> query, int size) {
                // your own condition, added to the filters of the URL: the client cannot remove it
        return dsl.select(query.selects()).from(orders)
                .where(query.filters().and(orders.field("status", String.class).ne("CANCELLED")))
                .orderBy(query.orders()).limit(size).fetch();
    }
}
```

The client cannot remove your condition: it does not come from the URL.

## One row, a count

For a single row, replace `fetch()` with `fetchOne()` and add the condition on the identifier. For a count, `dsl.fetchCount(orders, query.filters())` counts the rows without reading them.

## When `include` loads

A relation requested by `include` is a column of the query, filled with `multiset`: it is read with the row, in a single call to the database (see [Relations with jOOQ](/en/relations-jooq)).

## The page and its size

The page does not go through the library: with jOOQ, you write `limit` and `offset` yourself, from the parameters your API accepts.
