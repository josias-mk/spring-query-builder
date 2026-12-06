# What the URL may ask with JPA

This page completes [What the URL may ask](/en/declare) with what is specific to Spring Data JPA: `urlQuery()` on the repository, the named declarations, and what JPA checks at startup.

## On the repository: `urlQuery()`

The simplest place is a `urlQuery()` method on the repository of the entity:

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default UrlQueryDeclaration<Order> urlQuery() {
        return UrlQuery.of(Jpa.model(Order.class))
                // allows filter[status]=SHIPPED and filter[country]=France
                .filterables(
                        bind("status"),
                        bind("country", "customer.address.country"))
                // allows sort=order_date
                .sortables(
                        bind("order_date"))
                // allows include=customer
                .includables(
                        bind("customer"))
                .build();
    }

    // a second declaration, named partner: it allows less, and is used by /partner/orders
    @Declaration("partner")
    default UrlQueryDeclaration<Order> partnerQuery() {
        return UrlQuery.of(Jpa.model(Order.class))
                .sortables(
                        bind("order_date"))
                .build();
    }
}
```

The controller of [Getting started](/en/start-jpa) receives `ParsedQuery<Order> query`. The library then looks for the `urlQuery()` of the repository of `Order`. `GET /orders?filter[status]=SHIPPED&sort=-order_date&size=3` returns orders 11, 10 and 8.

The second method, `partnerQuery()`, is for the next part.

## A named declaration

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.ParsedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PartnerOrderController {

    private final OrderService orders;

    PartnerOrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/partner/orders")
    // @Declaration("partner") picks the declaration named partner
    Page<OrderResponse> index(@Declaration("partner") ParsedQuery<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

`OrderService` is the service of [Getting started](/en/start-jpa): it reads only `query`, so it works with any declaration.

`GET /partner/orders?sort=order_date&size=3` returns orders 1, 2 and 3. `GET /partner/orders?filter[status]=SHIPPED` is rejected, because the `partner` declaration has no filter:

```json
{"detail":"undeclared parameter: filter[status]; allowed: none","instance":"/partner/orders","status":400,"title":"Bad Request","parameter":"filter[status]"}
```

Without `@Declaration`, the parameter uses the declaration without a name of the entity: `urlQuery()` of the repository.
## Where to write a named declaration

The `@Declaration` method may be in any bean of the application: the repository, the controller, or a `@Component` class of yours. It takes no argument and returns a `UrlQueryDeclaration` of the entity. Here, the staff declaration is written in its controller:

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StaffOrderController {

    private final OrderService orders;

    StaffOrderController(OrderService orders) {
        this.orders = orders;
    }

    // the declaration named staff is written in the controller itself
    @Declaration("staff")
    UrlQueryDeclaration<Order> staffQuery() {
        return UrlQuery.of(Jpa.model(Order.class))
                .filterables(
                        bind("status"))
                .sortables(
                        bind("freight"))
                .build();
    }

    @GetMapping("/staff/orders")
    Page<OrderResponse> index(@Declaration("staff") ParsedQuery<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

`GET /staff/orders?filter[status]=SHIPPED&sort=-freight&size=3` returns orders 5, 2 and 8. `sort=order_date` is rejected there.

A name holds for the whole application and for one entity. `@Declaration` without a name is also possible: it then replaces `urlQuery()` of the repository, and both together are refused.

## What JPA checks in addition

The library also checks each path with JPA, when the application has a single `EntityManagerFactory`. A field present in the Java class but not stored in the database, like a `@Transient` field, is refused this way. For a `note` filter on such a field, the message is `filter note: 'note' is not a mapped attribute of` followed by the name of the entity. This check does not see inside your own code (`custom(…)`).

A to-many relation or an element collection is recognized by its annotation on the class: `@OneToMany`, `@ManyToMany` or `@ElementCollection`. A Java field of type `List` without one of them, like a JSON column (`@JdbcTypeCode(SqlTypes.JSON)`), a `String[]` array or a `List` converted by `@Convert`, is a multi-value column: a value like any other. Sorting and `fields` take it as it is, and the database decides the order. A filter on it needs a conversion for its type, like any other filter.

The same check refuses two other cases:

- a field that JPA maps as a relation or a collection without these annotations on the class, for example declared in `orm.xml`. The message ends with `is mapped without @OneToMany, @ManyToMany or @ElementCollection on the class: not supported`;
- in `fields`, a field that is not a column, like a relation or an embedded object: `field customer: 'customer' is not a column`.

Without this check, for example with several `EntityManagerFactory`, call `Jpa.validate(urlQuery, metamodel)` yourself at startup with the JPA `Metamodel`. Otherwise these two cases are not refused.

## Without Spring MVC

The controller receives `query` thanks to the web module. Elsewhere, for example in a scheduled job, you read the parameters yourself with `read(…)`:

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

@Component
class ShippedOrdersReport {

    private final OrderRepository orders;

    ShippedOrdersReport(OrderRepository orders) {
        this.orders = orders;
    }

    List<Integer> shippedIds() {
        // no HTTP request here: the parameters of the URL are written in code
        ParsedQuery<Order> query = orders.urlQuery().read(Map.of(
                "filter[status]", List.of("SHIPPED"),
                "sort", List.of("order_date")));
        return orders.findAll(Translator.of(query).filters(), PageRequest.of(0, 20, Translator.of(query).sort())).map(Order::getId).toList();
    }
}
```

`read` takes the parameters as a map: each name with its list of values, as in the URL. It checks and rejects exactly as for an HTTP call. Here, they are the same parameters as the URL `?filter[status]=SHIPPED&sort=order_date`. Without Spring, nothing checks the declaration at startup: call `Jpa.validate(urlQuery(), entityManagerFactory.getMetamodel())` yourself.
