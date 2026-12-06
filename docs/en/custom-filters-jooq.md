# Your own filter with jOOQ

This page completes [Write your own filter](/en/custom-filters) with what is specific to jOOQ: the code, and what does not exist.

## The code of this page

A filter of yours receives the already converted value, in the type written in the function (`Boolean`, `LocalDate`), and returns a jOOQ `Condition`. `convert(…)` and `validate(…)` work as with JPA.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jooq.Jooq.custom;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import java.time.LocalDate;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;

class OrderFilters {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        // the columns of the table, read by name and type
        Field<String> status = orders.field("status", String.class);
        Field<LocalDate> orderDate = orders.field("order_date", LocalDate.class);
        return UrlQuery.of(Jooq.model(orders))
                .filterables(
                        // the text true or false becomes a Boolean, then your lambda gives the jOOQ condition
                        custom("shipped", (Boolean shipped) -> shipped ? status.eq("SHIPPED") : status.ne("SHIPPED")),
                        // the text of the date becomes a LocalDate, and your check refuses the other years with a 422 error
                        custom("ordered_from", (LocalDate date) -> orderDate.ge(date))
                                .validate(date -> date.getYear() == 2026, "the date must be in 2026"))
                .build();
    }
}
```

- `filter[shipped]=true` returns the shipped orders: 1, 2, 3, 5, 7, 8, 10 and 11. `filter[shipped]=false` returns the other 4: 4, 6, 9 and 12.
- `filter[ordered_from]=2026-06-01` returns orders 10, 11 and 12.
- `filter[ordered_from]=2025-06-01` is rejected with a 422 error and your message, `the date must be in 2026`. `filter[ordered_from]=yesterday` is rejected too: `unreadable value: yesterday`.

The code of the filter is written with the fields of the table (`orders.field("status", String.class)`) and the words of jOOQ.

## What does not exist with jOOQ

- A filter as a class (`JpaFilterQuery`): the one-function filter is enough, with `convert(…)` and `validate(…)`.
- A filter written with the getters of an entity (`field(Order::getShippedDate)`): jOOQ has no entity. Write the condition with the fields of the table.
- `hibernateFilter`: it is a Hibernate feature.

A filter written for JPA does not compile in a jOOQ declaration.
