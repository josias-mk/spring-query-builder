# Unknown parameters: `ignoreUnknown…`

By default, a filter, a sort or a relation that is not in `declaration()` gives a 400 error. This is on purpose: the client learns at once that it asks for something that does not exist, instead of receiving an unfiltered response without knowing it.

Sometimes it is better to ignore what is unknown rather than reject it. For example, an old version of a mobile application still sends `filter[old_field]=1`, and you do not want it to receive a 400 error. Three settings allow this, one for each kind of parameter.


## The declaration of this page

The settings are added to the declaration, before `build()`. `model` is `Jpa.model(Order.class)` with JPA and `Jooq.model(orders)` with jOOQ. The controller and `OrderResponse` are those of [Getting started with JPA](/en/start-jpa) or of [Getting started with jOOQ](/en/start-jooq).

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.path.TypedPathModel;

class OrderDeclaration {

    // model is Jpa.model(Order.class) with JPA and Jooq.model(orders) with jOOQ
    static <T, Q extends BaseQuery<T>> QueryDeclaration<T, Q> declaration(TypedPathModel<T, Q> model) {
        return QueryDeclaration.of(model)
                .filterables(
                        bind("status"),
                        bind("order_date"))
                .sortables(
                        bind("order_date"),
                        bind("freight"))
                .includables(
                        bind("customer"))
                .defaultSort("-order_date")
                // an unknown name in filter[...] is dropped instead of answering 400
                .ignoreUnknownFilters()
                // same for sort
                .ignoreUnknownSorts()
                // same for include
                .ignoreUnknownIncludes()
                .build();
    }
}
```

## What each setting does

- `ignoreUnknownFilters()` ignores an unknown filter. `filter[old_field]=1&filter[status]=NEW` returns the three new orders (12, 9 and 4), like `filter[status]=NEW` alone.
- `ignoreUnknownSorts()` ignores an unknown sort. `sort=garbage` uses the default sort: orders 12, 11, 10, from newest to oldest. In `sort=freight,garbage`, the known sort applies: orders 11, 4, 3, from the lowest freight to the highest. The default sort applies only if no known sort is left.
- `ignoreUnknownIncludes()` ignores an unknown relation. `include=garbage,customer` still loads the customer.

Each setting holds only for its kind of parameter. With `ignoreUnknownFilters()` alone, `sort=garbage` stays a 400 error.

A misspelt name with brackets, like `filter[status][eq][x]`, follows the same setting: it is ignored here, and rejected without the setting.

## What stays rejected

These settings only ignore unknown names. A known name is still checked:

- an unreadable value of a known filter: `filter[order_date]=pas-une-date` answers with a 422 error, `unreadable value: pas-une-date`;
- a forbidden comparison on a known filter: `filter[status][gt]=NEW` answers with a 400 error.

An unknown column in `fields` is always rejected when `declaration()` declares `selectables`. No setting ignores it: see [Columns](/en/columns).
