# Declaration with JPA

What does not depend on the tool is in [Declaration](/en/declare).

## On the repository: `declaration()`

The simplest place is a `declaration()` method on the repository of the entity:

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        return QueryDeclaration.of(Jpa.model(Order.class))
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
    default QueryDeclaration<Order, Query<Order>> partnerQuery() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .sortables(
                        bind("order_date"))
                .build();
    }
}
```

The controller of [Getting started](/en/start-jpa) receives `Query<Order> query`: the URL is read with the `declaration()` method of the repository of `Order`. `GET /orders?filter[status]=SHIPPED&sort=-order_date&size=3` returns orders 11, 10 and 8.

The second method, `partnerQuery()`, is the named declaration of the next section.

## A named declaration

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jpa.Query;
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
    Page<OrderResponse> index(@Declaration("partner") Query<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

The controller uses the service `OrderService` and the response `OrderResponse` of [Getting started](/en/start-jpa). The service reads only `query`, so it works with any declaration:

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class OrderService {

    private final OrderRepository orders;

    OrderService(OrderRepository orders) {
        this.orders = orders;
    }

    Page<OrderResponse> search(Query<Order> query, Pageable pageable) {
        // the page number and size come from pageable; the filters, the sort and the relations from query
        PageRequest page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return orders.findAll(query.specification(), page).map(OrderResponse::from);
    }
}
```

The response puts the customer name only when it is loaded, that is, with `include=customer`:

```java
package com.example.northwind.order;

import java.time.LocalDate;
import org.hibernate.Hibernate;

record OrderResponse(Integer id, LocalDate orderDate, OrderStatus status, String customer) {

    static OrderResponse from(Order order) {
        // the customer is read only if it is loaded: findAll loads it when the URL has include=customer
        boolean withCustomer = order.getCustomer() != null && Hibernate.isInitialized(order.getCustomer());
        return new OrderResponse(
                order.getId(),
                order.getOrderDate(),
                order.getStatus(),
                withCustomer ? order.getCustomer().getCompanyName() : null);
    }
}
```

`GET /partner/orders?sort=order_date&size=3` returns orders 1, 2 and 3. `GET /partner/orders?filter[status]=SHIPPED` is rejected, because the `partner` declaration has no filter:

```json
{"detail":"undeclared parameter: filter[status]; allowed: none","instance":"/partner/orders","status":400,"title":"Bad Request","parameter":"filter[status]"}
```

Without `@Declaration`, the parameter uses the declaration without a name of the entity: `declaration()` of the repository.

## Where to write a named declaration

The `@Declaration` method may be in any bean of the application: the repository, the controller, or a `@Component` class of yours. It takes no argument and returns a `QueryDeclaration` of the entity. Here, the staff declaration is written in its controller:

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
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
    QueryDeclaration<Order, Query<Order>> staffQuery() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        bind("status"))
                .sortables(
                        bind("freight"))
                .build();
    }

    @GetMapping("/staff/orders")
    Page<OrderResponse> index(@Declaration("staff") Query<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

`GET /staff/orders?filter[status]=SHIPPED&sort=-freight&size=3` returns orders 5, 2 and 8. `sort=order_date` is rejected there.

A name is unique for an entity, across the whole application. `@Declaration` without a name is also possible: it then replaces `declaration()` of the repository, and both together are refused.

## What JPA checks in addition

At startup, each path is also checked with JPA, when the application has a single `EntityManagerFactory`. A field present in the Java class but not stored in the database, like a `@Transient` field, is refused this way. For a `note` filter on such a field, the message is `filter note: 'note' is not a mapped attribute of` followed by the name of the entity. This check does not see inside your own code (`custom(…)`).

A to-many relation or an element collection is recognized by its annotation on the class: `@OneToMany`, `@ManyToMany` or `@ElementCollection`. A Java field of type `List` without one of them, like a JSON column (`@JdbcTypeCode(SqlTypes.JSON)`), a `String[]` array or a `List` converted by `@Convert`, is a multi-value column: a value like any other. Sorting and `fields` take it as it is, and the database decides the order. A filter on it needs a conversion for its type, like any other filter.

The same check refuses two other cases:

- a field that JPA maps as a relation or a collection without these annotations on the class, for example declared in `orm.xml`. The message ends with `is mapped without @OneToMany, @ManyToMany or @ElementCollection on the class: not supported`;
- in `fields`, a field that is not a column, like a relation or an embedded object: `field customer: 'customer' is not a column`.

Without this check, for example with several `EntityManagerFactory`, call `Jpa.validate(declaration, metamodel)` yourself at startup with the JPA `Metamodel`. Otherwise these two cases are not refused.
