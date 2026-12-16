# Your own filter with jOOQ

The idea of a filter of your own is explained in [Write your own filter](/en/custom-filters).

## The code of this page

A filter of yours receives the already converted value, in the type written in the function (`Boolean`, `LocalDate`), and returns a jOOQ `Condition`. `convert(…)` and `validate(…)` are explained in [Write your own filter](/en/custom-filters).

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import java.time.LocalDate;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;

class OrderFilters {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        // the columns of the table, read by name and type
        Field<String> status = orders.field("status", String.class);
        Field<LocalDate> orderDate = orders.field("order_date", LocalDate.class);
        return QueryDeclaration.of(Jooq.model(orders))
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

## A filter as a class: `JooqFilterQuery`

When the filter has several steps, a class keeps them tidy. You implement `JooqFilterQuery<Value>`. Only `condition` is required. `convert` and `validate` are optional: without `convert`, the text is converted into the type of the value.

For `filter[freight_range]=30:70`, the library calls three methods in this order:

1. `convert("30:70")` turns the text of the URL into a value: a `Range` from 30 to 70.
2. `validate(range)` checks the value. An `IllegalArgumentException` thrown here is a 422 error with its message.
3. `condition(range)` turns the value into a jOOQ `Condition`.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jooq.JooqFilterQuery;
import java.math.BigDecimal;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;

final class FreightRange implements JooqFilterQuery<FreightRange.Range> {

    record Range(BigDecimal min, BigDecimal max) {}

    private final Field<BigDecimal> freight;

    FreightRange(Table<Record> orders) {
        this.freight = orders.field("freight", BigDecimal.class);
    }

    // 1. the text 30:70 becomes a Range
    @Override
    public Range convert(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("expected min:max, for example 30:70");
        }
        return new Range(new BigDecimal(parts[0]), new BigDecimal(parts[1]));
    }

    // 2. the Range is checked: an error here is a 422
    @Override
    public void validate(Range range) {
        if (range.min().compareTo(range.max()) > 0) {
            throw new IllegalArgumentException("the minimum must not exceed the maximum");
        }
    }

    // 3. the Range becomes the condition: the freight is between the two numbers
    @Override
    public Condition condition(Range range) {
        return freight.between(range.min(), range.max());
    }
}
```

The declaration gives an instance of the class to `custom`:

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import io.github.josiasmk.querybuilder.jooq.Query;
import org.jooq.Record;
import org.jooq.Table;

class OrderRanges {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        return QueryDeclaration.of(Jooq.model(orders))
                .filterables(custom("freight_range", new FreightRange(orders)))
                .build();
    }
}
```

- `filter[freight_range]=30:70` returns orders 2, 8, 10 and 12, whose freight is 61.02, 45.30, 33.10 and 70.00.
- `filter[freight_range]=30` has no colon: `convert` throws an `IllegalArgumentException`, and the client receives a 422 error with its message, `expected min:max, for example 30:70`.
- `filter[freight_range]=70:30` has a minimum above the maximum: `validate` rejects it with a 422 error and its message, `the minimum must not exceed the maximum`.

## What does not exist with jOOQ

- A filter written with the getters of an entity (`field(Order::getShippedDate)`): jOOQ has no entity. Write the condition with the fields of the table.
- `hibernateFilter`: it is a Hibernate feature.

A filter written for JPA does not compile in a jOOQ declaration.
