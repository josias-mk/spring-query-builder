# Sums and groupings with jOOQ

This page completes [Sums and groupings](/en/totals) with what is specific to jOOQ: the code, and the absence of a trap.

## The code of this page

With jOOQ, your query is already a jOOQ query: you put `groupBy` in it and the condition of the URL, `Translator.of(query).filters()`, which is a jOOQ `Condition`.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jooq.Translator;
import java.math.BigDecimal;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;

class OrderTotals {

    private final DSLContext dsl;
    private final Table<Record> orders;

    OrderTotals(DSLContext dsl, Table<Record> orders) {
        this.dsl = dsl;
        this.orders = orders;
    }

    Map<String, BigDecimal> freightByCustomer(ParsedQuery<Record> query) {
        Field<String> customer = orders.field("customer_id", String.class);
        // the grouping is yours: the sum of the freight of each customer
        Field<BigDecimal> total = DSL.sum(orders.field("freight", BigDecimal.class));
        return dsl.select(customer, total)
                .from(orders)
                // the filters of the URL apply before the grouping
                .where(Translator.of(query).filters())
                .groupBy(customer)
                .fetchMap(customer, total);
    }
}
```

The controller calls it with the read query, like any method. `GET /orders/freight-by-customer?filter[status]=SHIPPED` returns `{"ALFKI":95.48,"BONAP":12.50,"ERNSH":140.00,"FRUIT":67.30,"HANAR":33.10}`. `filter[country]=France` keeps the two French customers.

## No `@Query` trap

With Spring Data, a `@Query` method that receives the condition ignores it without an error. With jOOQ, the condition is a piece of your query: it is always applied. The client does not choose the grouping; the sort and the page apply only if your query receives them.
