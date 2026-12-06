# Execute with JPA: `filters()` and `sort()`

This page completes [Execute the query](/en/execute) with what is specific to Spring Data JPA: the most common calls of your repository.

## The code of this page

The repository is the one of [Getting started](/en/start-jpa). The controller has four routes, one per call, and passes the read URL to a service:

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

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
}
```

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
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
    Page<OrderResponse> index(ParsedQuery<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }

    @GetMapping("/orders/{id}")
    ResponseEntity<OrderResponse> show(@PathVariable int id, ParsedQuery<Order> query) {
        return orders.find(id, query).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/orders/count")
    long count(ParsedQuery<Order> query) {
        return orders.count(query);
    }

    @GetMapping("/orders/open")
    Page<OrderResponse> open(ParsedQuery<Order> query, Pageable pageable) {
        return orders.searchOpen(query, pageable);
    }
}
```

The service does the work of each route:

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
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

    Page<OrderResponse> search(ParsedQuery<Order> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        return orders.findAll(Translator.of(query).filters(), pageRequest).map(order -> OrderResponse.from(order, query));
    }

    Optional<OrderResponse> find(int id, ParsedQuery<Order> query) {
        // your own condition: the id of the path, added to the filters of the URL
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(Translator.of(query).filters().and(thisOne)).map(order -> OrderResponse.from(order, query));
    }

    long count(ParsedQuery<Order> query) {
        // the number of orders that pass the filters of the URL
        return orders.findBy(Translator.of(query).filters(), q -> q.count());
    }

    Page<OrderResponse> searchOpen(ParsedQuery<Order> query, Pageable pageable) {
        // your own condition, added to the filters of the URL: the client cannot remove it
        Specification<Order> notCancelled = (order, criteria, cb) -> cb.notEqual(order.get("status"), OrderStatus.CANCELLED);
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        return orders.findAll(Translator.of(query).filters().and(notCancelled), pageRequest).map(order -> OrderResponse.from(order, query));
    }
}
```

`OrderResponse` is the one of [Getting started](/en/start-jpa).

## A page: `findAll`

`findAll(Translator.of(query).filters(), pageRequest)` returns a page of orders. It is the `/orders` route, explained step by step in [Getting started](/en/start-jpa#_4-receive-the-read-url-then-read-the-database).

The page and its size are not read by the library. Spring Data reads them itself in the URL, in the `Pageable`. By default, its parameters are called `page` (from 0) and `size`. `GET /orders?filter[country]=France&sort=-order_date&page=1&size=4` returns the second page of four French orders: 4 and 3, the two oldest of the six.

You change these names in `application.properties`, with the Spring Data settings: `spring.data.web.pageable.page-parameter`, `size-parameter`, `one-indexed-parameters` (pages counted from 1) and `max-page-size`. The Northwind example sets them this way: `?paginate=2` for the size, and pages that start at 1.

Each row is on one page only, even when the sort gives two rows the same value: see [Two rows with the same value](/en/sorts#two-rows-with-the-same-value).

## A single row: `findOne`

`/orders/{id}` returns one order. The condition of the URL is completed with "the id is `id`", with `and`:

- `GET /orders/2?include=customer` returns order 2 with its customer: `{"id":2,"orderDate":"2026-02-05","status":"SHIPPED","customer":"Alfreds Futterkiste"}`.
- `GET /orders/2` returns the same order, with `"customer":null`.
- `GET /orders/2?filter[status]=NEW` answers 404: order 2 exists, but it is shipped, so it does not meet the filter.
- `GET /orders/99` answers 404.

## A count: `findBy`

`findBy(Translator.of(query).filters(), q -> q.count())` counts the rows without reading them. `GET /orders/count?filter[country]=France` answers `6`.

`include` has no effect on a count: nothing is loaded. `GET /orders/count?filter[country]=France&include=customer` also answers `6`.

`findBy` can also return the first row (`q -> q.first()`) or a page of another class than the entity (`q -> q.as(…).page(pageRequest)`): see the Spring Data documentation on `findBy`.

## Add a condition of your own: `and`

A route may impose its own condition, on top of the client's. `/orders/open` never shows cancelled orders: `Translator.of(query).filters().and(notCancelled)`.

- `GET /orders?filter[country]=Austria` returns orders 5 and 6.
- `GET /orders/open?filter[country]=Austria` returns only order 5: order 6 is cancelled.

The client cannot remove your condition: it does not come from the URL.

## When `include` loads, and when it does not

`include=customer` loads the customer in the same SQL query when you read entities: `findAll`, `findOne`, and a page of entities. A to-many relation (`include=details`) loads when your response reads it, in one query for the whole page: see [A to-many relation](/en/relations#a-to-many-relation). It loads nothing when no entity is read, as for a count, nor when your query returns columns instead of entities (see [Columns](/en/columns-jpa)).

## See also

- Read only some columns: [Columns](/en/columns-jpa).
- A sum or a grouping: [Sums and groupings](/en/totals).
- Turn on a Hibernate filter of the entity: [Turn on a Hibernate filter](/en/hibernate-filter).

