# Execute with JPA: `specification()`

What the library gives you is explained in [Execute the query](/en/execute).

## The code of this page

The repository is the one of [Getting started](/en/start-jpa). The controller has four routes, one per call, and passes the read URL to a service:

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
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
}
```

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    private final OrderService orders;

    OrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/orders")
    Page<OrderResponse> index(Query<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }

    @GetMapping("/orders/{id}")
    ResponseEntity<OrderResponse> show(@PathVariable int id, Query<Order> query) {
        return orders.find(id, query).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/orders/count")
    long count(Query<Order> query) {
        return orders.count(query);
    }

    @GetMapping("/orders/open")
    Page<OrderResponse> open(Query<Order> query, Pageable pageable) {
        return orders.searchOpen(query, pageable);
    }
}
```

The service does the work of each route:

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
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

    Optional<OrderResponse> find(int id, Query<Order> query) {
        // your own condition: the id of the path, added to the filters of the URL
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(query.specification().and(thisOne)).map(OrderResponse::from);
    }

    long count(Query<Order> query) {
        // the number of orders that pass the filters of the URL
        return orders.findBy(query.specification(), q -> q.count());
    }

    Page<OrderResponse> searchOpen(Query<Order> query, Pageable pageable) {
        // your own condition, added to the filters of the URL: the client cannot remove it
        Specification<Order> notCancelled = (order, criteria, cb) -> cb.notEqual(order.get("status"), OrderStatus.CANCELLED);
        PageRequest page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return orders.findAll(query.specification().and(notCancelled), page).map(OrderResponse::from);
    }
}
```

The response `OrderResponse` is the one of [Getting started](/en/start-jpa): it puts the customer name only if it is loaded, which `include=customer` obtains.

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

## A page: `findAll`

`orders.findAll(query.specification(), page)` returns a page of orders, sorted as the URL asks, with the relations asked by `include`. The page number and the size come from `pageable`. It is the `/orders` route, explained step by step in [Getting started](/en/start-jpa#_4-receive-the-read-url-then-read-the-database).

The page and its size do not go through the library: Spring Data reads them in the URL and puts them in the `Pageable`. By default, its parameters are called `page` (from 0) and `size`. `GET /orders?filter[country]=France&sort=-order_date&page=1&size=4` returns the second page of four French orders: 4 and 3, the two oldest of the six.

You change these names in `application.properties`, with the Spring Data settings: `spring.data.web.pageable.page-parameter`, `size-parameter`, `one-indexed-parameters` (pages counted from 1) and `max-page-size`. The Northwind example sets them this way: `?paginate=2` for the size, and pages that start at 1.

Each row is on one page only, even when the sort gives two rows the same value: see [Two rows with the same value](/en/sorts#two-rows-with-the-same-value).

## A single row: `findOne`

`/orders/{id}` returns one order. The condition of the URL is completed with "the id is `id`", with `and`:

- `GET /orders/2?include=customer` returns order 2 with its customer: `{"id":2,"orderDate":"2026-02-05","status":"SHIPPED","customer":"Alfreds Futterkiste"}`.
- `GET /orders/2` returns the same order, with `"customer":null`.
- `GET /orders/2?filter[status]=NEW` answers 404: order 2 exists, but it is shipped, so it does not meet the filter.
- `GET /orders/99` answers 404.

## A count: `findBy`

`findBy(query.specification(), q -> q.count())` counts the rows without reading them. `GET /orders/count?filter[country]=France` answers `6`.

`include` has no effect on a count: nothing is loaded. `GET /orders/count?filter[country]=France&include=customer` also answers `6`.

`findBy` can also return the first row (`q -> q.first()`) or a page of another class than the entity (`q -> q.as(…).page(pageRequest)`): see the Spring Data documentation on `findBy`.

## Add a condition of your own: `and`

A route may impose its own condition, on top of the client's. `/orders/open` never shows cancelled orders. `notCancelled` is the `Specification<Order>` written in `searchOpen` above; the route adds it to the condition of the client: `findAll(query.specification().and(notCancelled), page)`. Without a filter in the URL, `query.specification()` removes no order: `/orders/open` then returns every order that is not cancelled.

- `GET /orders?filter[country]=Austria` returns orders 5 and 6.
- `GET /orders/open?filter[country]=Austria` returns only order 5: order 6 is cancelled.

The client cannot remove your condition: it does not come from the URL.

## When `include` loads, and when it does not

`include=customer` loads the customer in the same SQL query when you read entities: `findAll`, `findOne`, and a page of entities. A to-many relation (`include=details`) is loaded by `findAll` and `findOne` after the main query, in one query for the whole page: see [Relations with JPA](/en/relations-jpa#how-relations-are-loaded). It loads nothing when no entity is read, as for a count, nor when your query returns columns instead of entities (see [Columns](/en/columns-jpa)).

## See also

- Read only some columns: [Columns](/en/columns-jpa).
- A sum or a grouping: [Sums and groupings](/en/totals).
- Turn on a Hibernate filter of the entity: [Turn on a Hibernate filter](/en/hibernate-filter).

