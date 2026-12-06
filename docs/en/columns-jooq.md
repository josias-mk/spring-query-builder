# Columns with jOOQ

This page completes [Columns](/en/columns) with what is specific to jOOQ: there is no separate route, and what counts as a column is simpler.

## No separate route

With JPA, `findAll` returns whole entities: you need a query of your own to read only some columns. With jOOQ, you always write the query, and `Translator.of(query).columns()` already returns the columns to read:

- without `selectables`, all the columns of the table;
- with `selectables`, the declared columns;
- with `fields`, only those the client chooses among the declared columns, named as in the URL;
- plus the relations requested by `include` and the computations (see [Relations with jOOQ](/en/relations-jooq) and [Computations with jOOQ](/en/computations-jooq)).

The same repository method therefore serves the `/orders` route and a columns route:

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
        // columns = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }
}
```

With `fields=id,status`, the returned row has only the columns `id` and `status`.

## What counts as a column

jOOQ sees the columns of the table: a field is a column, whatever its type. There is no embedded object: an address stored in the row is simply the columns `country`, `city`… of the table, and `bind("country")` is enough. A relation and a path through a relation cannot be in `selectables`, as with JPA.

## The total for a page

`findAll` does not return the total number of rows. If your API must give it, add to `OrderRepository` a second method that counts the rows with the same condition, `translator.filters()`:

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
        // columns = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }

    int total(ParsedQuery<Record> query) {
        // the number of rows that pass the filters of the URL
        return dsl.fetchCount(orders, Translator.of(query).filters());
    }
}
```
