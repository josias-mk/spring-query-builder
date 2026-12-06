# Your own filter with JPA

This page completes [Write your own filter](/en/custom-filters) with what is specific to Spring Data JPA: the code, the filter as a class, the condition without a `Specification`, and the Hibernate filter.

## The code of this page

The examples use this repository. The controller and `OrderResponse` are those of [Getting started with JPA](/en/start-jpa).

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.condition.Conditions.field;
import static io.github.mkjosias.querybuilder.jpa.Jpa.custom;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default UrlQueryDeclaration<Order> urlQuery() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return UrlQuery.of(Jpa.model(Order.class))
                .filterables(
                        // the text of filter[ordered_from] becomes a LocalDate, then your lambda gives the condition
                        custom("ordered_from", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date)),
                        // the text true or false becomes a Boolean
                        custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped)),
                        // your own conversion: the text is an Instant, turned into a date in Paris
                        custom("ordered_from_instant", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
                                .convert(raw -> Instant.parse(raw).atZone(ZoneId.of("Europe/Paris")).toLocalDate()),
                        // your own check: a date in the future is refused with a 422 error
                        custom("ordered_from_past", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
                                .validate(date -> !date.isAfter(LocalDate.now()), "the date is in the future"),
                        // a filter written as a class: PlaceFilter, below
                        custom("place", new PlaceFilter()),
                        // you receive the raw text and the conversion yourself; here the text is not read
                        UrlQuery.custom("not_shipped", (raw, conversion) -> field(Order::getShippedDate).isEmpty()))
                .sortables(
                        UrlQuery.bind("order_date"))
                .build();
    }
}
```


## A filter as a class: `JpaFilterQuery`

When the filter has several steps, a class keeps them tidy. You implement `JpaFilterQuery<Entity, Value>`. Only `condition` is required. `convert` and `validate` are optional: without `convert`, the text is converted into the type of the value.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.jpa.JpaFilterQuery;
import org.springframework.data.jpa.domain.Specification;

final class PlaceFilter implements JpaFilterQuery<Order, PlaceFilter.Place> {

    record Place(String country, String city) {}

    // 1. the text France:Lyon becomes a Place
    @Override
    public Place convert(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
        return new Place(parts[0], parts[1]);
    }

    // 2. the Place is checked: an error here is a 422
    @Override
    public void validate(Place place) {
        if (place.country().isBlank() || place.city().isBlank()) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
    }

    // 3. the Place becomes the condition: the orders of the customers of this country and city
    @Override
    public Specification<Order> condition(Place place) {
        return (order, query, cb) -> cb.and(
                cb.equal(order.get("customer").get("address").get("country"), place.country()),
                cb.equal(order.get("customer").get("address").get("city"), place.city()));
    }
}
```

In the repository, `custom("place", new PlaceFilter())` plugs the class in:

- `filter[place]=France:Lyon` returns orders 7, 8 and 9.
- `filter[place]=Lyon` has no colon: `convert` throws an `IllegalArgumentException`, and the client receives a 422 error with its message, `expected country:city, for example France:Lyon`.
- `filter[place]=France:` has an empty city: `validate` rejects it, with the same message.

An `IllegalArgumentException` thrown in `convert` or `validate` gives a 422 error with its message. Another exception thrown by the conversion gives a 422 error with `unreadable value: …`.

## A condition without JPA: `UrlQuery.custom`

You may also write the condition with the words of the library, which depend on no database. The database module then translates it. The day another database module exists, this filter will work unchanged.

The `not_shipped` filter of the repository keeps the orders without a shipping date: `filter[not_shipped]=yes` returns orders 4, 6, 9 and 12. It does not read the value: any non-empty value turns it on.

`UrlQuery.custom(name, (raw, conversion) -> condition)` receives the text of the URL (`raw`) and the conversion tool (`conversion`), to read the value if you need it. `field(Order::getShippedDate)` points at a field of the entity by its getter.

The possible words are those of the URL comparisons:

- `is`, `isNot`, `in`: `field(Order::getStatus).is(OrderStatus.SHIPPED)`;
- `greaterThan`, `lessThan`, `atLeast`, `atMost`, `between`: `field(Order::getOrderDate).atLeast(day)`;
- `contains`, `startsWith`, `endsWith`: `field(Customer::getCompanyName).startsWith("Ha")`;
- `isEmpty`, `isNotEmpty`: `field(Order::getShippedDate).isEmpty()`;
- `and`, `or`, to combine them: `field(Order::getShippedDate).isEmpty().or(field(Order::getFreight).greaterThan(new BigDecimal("60")))`.

What these words cannot say is written with `custom(…)` and a `Specification`, as in [The code of this page](#the-code-of-this-page).

## A Hibernate filter already written on the entity

If your entity carries a Hibernate `@Filter`, the URL can turn it on without you writing a condition: see [Turn on a Hibernate filter](/en/hibernate-filter).

