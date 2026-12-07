# Columns with jOOQ

With jOOQ, you read the columns with the ordinary query: there is no separate route. What the client writes in `fields` is explained in [Columns](/en/columns).

## No separate route

With jOOQ, you always write the query, and `query.selects()` already returns the columns to read:

- without `selectables`, all the columns of the table;
- with `selectables`, the declared columns;
- with `fields`, only those the client chooses among the declared columns, named as in the URL;
- plus the relations requested by `include` and the computations (see [Relations with jOOQ](/en/relations-jooq) and [Computations with jOOQ](/en/computations-jooq)).

The same repository method therefore serves the `/orders` route and a columns route:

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
        // selects = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }
}
```

With `fields=id,status`, the returned row has only the columns `id` and `status`.

## What counts as a column

jOOQ sees the columns of the table: a field is a column, whatever its type. There is no embedded object: an address stored in the row is simply the columns `country`, `city`… of the table, and `bind("country")` is enough. A relation and a path through a relation cannot be in `selectables`.

## The total for a page

`findAll` does not return the total number of rows. If your API must give it, add to `OrderRepository` a second method that counts the rows with the same condition, `query.filters()`:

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
        // selects = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }

    int total(Query<Record> query) {
        // the number of rows that pass the filters of the URL
        return dsl.fetchCount(orders, query.filters());
    }
}
```
