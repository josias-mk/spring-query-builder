# A complete example with JPA

The Northwind application of the repository (`examples/northwind`) sells goods to customers. A client opens the first page, of two orders, of the orders of the French customers with a freight above 20, newest first, with the customer of each order. The files of the `order` folder that this HTTP request goes through, in that order. The other folders (`customer`, `employee`, `product`) follow the same pattern.

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date&paginate=2
  │
  1. application.properties    Spring reads page and paginate
  2. NorthwindApplication      registers the argument of the library
  3. OrderController           receives the argument `query` and passes it to the service
  4. OrderService              `Translator.of(query)` gives filters() and sort(); findAll of Spring Data reads the database
  5. UrlQueryExceptionHandler  a refused URL becomes a 400 or 422 answer
  6. OrderRepository           urlQuery() says what the URL may ask
```

`application.properties`: Spring reads `?paginate=2` (and `&page=2` for the next page). The other lines configure the database of the example.

```properties
spring.data.web.pageable.size-parameter=paginate
spring.data.web.pageable.one-indexed-parameters=true
spring.data.web.pageable.max-page-size=50

spring.jackson.default-property-inclusion=non_null
spring.jpa.open-in-view=false
spring.jpa.properties.hibernate.default_batch_fetch_size=50
spring.jpa.hibernate.ddl-auto=create
spring.jpa.defer-datasource-initialization=true

spring.sql.init.mode=always
spring.sql.init.data-locations=classpath:db/data.sql
```

`NorthwindApplication.java`: one annotation registers the argument of `query-builder-web` (see [Getting started](/en/start-jpa#_2-turn-the-library-on)).

```java
package com.example.northwind;

import io.github.mkjosias.querybuilder.web.EnableUrlQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableUrlQuerySupport
public class NorthwindApplication {}
```

`OrderController.java`: the argument `ParsedQuery<Order> query` is the result of reading the URL of each HTTP request. The declaration of what the URL may ask is not here: it is the method `urlQuery()` of the repository, `OrderRepository.java` ([What the URL may ask](/en/declare) gives the other places).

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
}
```

`OrderService.java`: it translates the URL for Spring Data, reads the database and builds the response, in a read-only transaction.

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
        // the page number and size of Spring Data, with the sort of the URL
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        // the filters of the URL are the condition of findAll
        return orders.findAll(Translator.of(query).filters(), pageRequest).map(order -> OrderResponse.from(order, query));
    }

    Optional<OrderResponse> find(int id, ParsedQuery<Order> query) {
        // your own condition: the id of the path, added to the filters of the URL
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(Translator.of(query).filters().and(thisOne)).map(order -> OrderResponse.from(order, query));
    }
}
```

`PlaceFilter.java`: a filter of its own, written as a class: it converts `France:Lyon` to a `Place`, checks it, and returns a Spring Data `Specification`. `filter[place]=France:Lyon` is the orders of the customers of a city; `filter[place]=Lyon` is a 422 with the message of the class.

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

`OrderResponse.java` and `CustomerResponse.java`: what the API sends. A relation that the client did not ask for is left out (`query.includes(…)` returns `false`); with `include=customer` it is there.

```java
package com.example.northwind.order;

import com.example.northwind.customer.CustomerResponse;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

record OrderResponse(
        Integer id,
        LocalDate orderDate,
        LocalDate shippedDate,
        BigDecimal freight,
        OrderStatus status,
        CustomerResponse customer,
        List<Line> details) {

    static OrderResponse from(Order order, ParsedQuery<Order> query) {
        return new OrderResponse(
                order.getId(),
                order.getOrderDate(),
                order.getShippedDate(),
                order.getFreight(),
                order.getStatus(),
                query.includes("customer") && order.getCustomer() != null
                        ? CustomerResponse.from(order.getCustomer())
                        : null,
                query.includes("details")
                        ? order.getDetails().stream().map(Line::from).toList()
                        : null);
    }

    record Line(BigDecimal unitPrice, Integer quantity, BigDecimal discount) {

        static Line from(OrderDetail detail) {
            return new Line(detail.getUnitPrice(), detail.getQuantity(), detail.getDiscount());
        }
    }
}
```

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CustomerResponse(
        String id,
        String companyName,
        String contactName,
        String country,
        String city,
        List<Placed> orders,
        List<Placed> shippedOrders) {

    public static CustomerResponse from(Customer customer) {
        return from(customer, null, null);
    }

    public static CustomerResponse from(Customer customer, ParsedQuery<Customer> query) {
        return from(
                customer,
                query.includes("orders") ? customer.getOrders() : null,
                query.includes("shippedOrders") ? customer.getShippedOrders() : null);
    }

    private static CustomerResponse from(Customer customer, List<Order> orders, List<Order> shippedOrders) {
        Address address = customer.getAddress();
        return new CustomerResponse(
                customer.getId(),
                customer.getCompanyName(),
                customer.getContactName(),
                address.getCountry(),
                address.getCity(),
                orders == null ? null : orders.stream().map(Placed::from).toList(),
                shippedOrders == null ? null : shippedOrders.stream().map(Placed::from).toList());
    }

    public record Placed(Integer id, LocalDate orderDate, BigDecimal freight) {

        static Placed from(Order order) {
            return new Placed(order.getId(), order.getOrderDate(), order.getFreight());
        }
    }
}
```

`OrderRepository.java`: the method `urlQuery()` says what the URL may ask, once ([What the URL may ask](/en/declare)); the library finds it by the entity of the argument. `FreightTotals` is a method of your own for sums, described in [Sums and groupings](/en/totals); the HTTP request of this page does not use it.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.UrlQuery.anyMatch;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.custom;
import static io.github.mkjosias.querybuilder.jpa.Jpa.hibernateFilter;
import static io.github.mkjosias.querybuilder.jpa.Jpa.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order>, FreightTotals {

    default UrlQueryDeclaration<Order> urlQuery() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return UrlQuery.of(Jpa.model(Order.class))
                // what the client may write in filter[...]
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("shipped_date"),
                        // only equality and gt are allowed on the freight
                        bind("freight").operators(GREATER_THAN),
                        // through the customer of the order, and its address
                        bind("country", "customer.address.country"),
                        bind("city", "customer.address.city"),
                        // several customers are separated by ; so that a comma stays in a value
                        bind("customer", "customer.id").separator(";"),
                        // keeps an order if the text is in the company name of the customer or the last name of the employee
                        anyMatch("search", contains("customer.companyName"), contains("employee.lastName")),
                        // your own filters, with their own conversion
                        custom("place", new PlaceFilter()),
                        custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped)),
                        // the Hibernate filter of the entity
                        hibernateFilter("min_freight", "minFreight"))
                // what the client may write in sort
                .sortables(
                        bind("freight"),
                        bind("order_date"),
                        bind("company", "customer.companyName"))
                // what the client may write in fields
                .selectables(
                        bind("id"),
                        bind("order_date"),
                        bind("shipped_date"),
                        bind("freight"),
                        bind("status"))
                // what the client may write in include: relations, and computed values
                .includables(
                        bind("customer"),
                        bind("details"),
                        bind("details_product", "details.product"),
                        includable.count("details_count", "details"),
                        includable.sum("quantity_total", "details.quantity"))
                // the columns of the customer, for fields[customer]
                .selectables("customer",
                        bind("id"),
                        bind("company_name", "companyName"))
                // the sort when the URL has none
                .defaultSort("-order_date")
                .build();
    }
}
```

`UrlQueryExceptionHandler.java`: both exceptions of the library extend `UrlQueryException`, which carries the status and the parameter at fault.

```java
package com.example.northwind.system;

import io.github.mkjosias.querybuilder.error.UrlQueryException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class UrlQueryExceptionHandler {

    @ExceptionHandler(UrlQueryException.class)
    ProblemDetail handle(UrlQueryException exception) {
        // the HTTP status of the exception: 400 or 422
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        // the parameter of the URL that is refused
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

The entities (`Order`, `OrderDetail`, `Customer`, …) are plain JPA classes: see `examples/northwind/src/main/java/com/example/northwind`. The test data is `db/data.sql`. The customers have a sort of their own and a to-many relation limited to the shipped orders (`CustomerRepository`, `Customer`).

## What the API answers

| HTTP request | Answer |
|---|---|
| `/orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date&paginate=2` | orders 12 and 8, newest first, with their customer; 3 orders in all, the third (order 7) is on `&page=2` |
| `/orders?include=details&sort=order_date` | each order of the page with its lines; the lines of the whole page come in a single extra SQL query |
| `/orders?filter[customer]=ALFKI;BONAP` | both customers (the separator of this filter is `;`) |
| `/orders?filter[country]=France` | the orders of the French customers (the filter goes through the customer) |
| `/orders?filter[freight][gt]=30` | the orders with a freight above 30 |
| `/orders?filter[order_date][gte]=2026-06-01` | the orders from that day on |
| `/orders?filter[order_date][between]=2026-02-01,2026-03-31` | orders 2, 3, 4 and 5 |
| `/orders?filter[shipped_date][null]=true` | the orders without a shipping date |
| `/orders?filter[city][starts]=Ly` | the orders of the customers whose city starts with `Ly` |
| `/orders?filter[search]=ha` | `ha` in the company name or in the last name of the employee: orders 5, 6, 8, 10 and 11 |
| `/orders?filter[place]=France:Lyon` | orders 7, 8 and 9 (the filter of its own) |
| `/orders?filter[shipped]=1` | the shipped orders: `1` reads as `true`, and `false` gives the others |
| `/orders?filter[min_freight]=20` | the orders with a freight of 20 or more, by the Hibernate filter of the entity |
| `/orders?filter[debtor]=57` | 400, unknown filter |
| `/orders?filter[freight][lt]=5` | 400, comparison not allowed for the freight |
| `/orders?include=media` | 400, relation missing from `urlQuery()` |
| `/orders?sort=created_at` | 400, sort missing from `urlQuery()` |
| `/orders?filter[order_date][gte]=yesterday` | 422 on `filter.order_date` |
| `/orders?filter[status]=LOST` | 422 on `filter.status` |
| `/orders?paginate=500` | 50 rows at most (`max-page-size`) |
| `/orders/2?include=customer` | the order with its customer |
| `/orders/99` | 404 |
