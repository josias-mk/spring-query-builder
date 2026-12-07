# A complete example with JPA

The Northwind application of the repository (`examples/northwind`) sells goods to customers. A client opens the first page, of two orders, of the orders of the French customers with a freight above 20, newest first, with the customer of each order. Here, in order, are the files of the `order` folder that this request goes through. The other folders (`customer`, `employee`, `product`) follow the same pattern.

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date&paginate=2
  │
  1. application.properties    Spring reads page and paginate
  2. NorthwindApplication      turns the library on
  3. OrderController           receives the argument `query` and passes it to the service
  4. OrderService              `findAll(query.specification(), page)` reads the database: condition, order and requested relations
  5. QueryExceptionHandler  a refused URL becomes a 400 or 422 answer
  6. OrderRepository           declaration() says what the URL may ask
```

`application.properties`: Spring reads `?paginate=2` (and `&page=2` for the next page). The other lines configure the database of the example.

```properties
spring.data.web.pageable.size-parameter=paginate
spring.data.web.pageable.one-indexed-parameters=true
spring.data.web.pageable.max-page-size=50

spring.jackson.default-property-inclusion=non_null
spring.jpa.open-in-view=false
spring.jpa.hibernate.ddl-auto=create
spring.jpa.defer-datasource-initialization=true

spring.sql.init.mode=always
spring.sql.init.data-locations=classpath:db/data.sql
```

`NorthwindApplication.java`: one annotation turns on `query-builder-web`, which gives the `query` parameter to the controllers (see [Getting started](/en/start-jpa#_2-turn-the-library-on)).

```java
package com.example.northwind;

import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableQuerySupport
public class NorthwindApplication {}
```

`OrderController.java`: the argument `Query<Order> query` is the result of reading the URL of each HTTP request; its type follows the tool of the declaration (`Jpa.model`). The declaration of what the URL may ask is not here: it is the method `declaration()` of the repository, `OrderRepository.java` ([Declaration](/en/declare) gives the other places).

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
}
```

`OrderService.java`: it takes the condition from `query`, reads the database, loads the requested to-many relations and builds the response, in a read-only transaction.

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
}
```

`PlaceFilter.java`: a filter of its own, written as a class: it converts `France:Lyon` to a `Place`, checks it, and returns a Spring Data `Specification`. `filter[place]=France:Lyon` is the orders of the customers of a city; `filter[place]=Lyon` is a 422 with the message of the class.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.JpaFilterQuery;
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

`OrderResponse.java` and `CustomerResponse.java`: what the API sends. A relation that is not loaded is left out (`Hibernate.isInitialized(…)` returns `false`); with `include=customer`, `findAll` loads it and it is there. `findAll(query.specification(), page)` also loads the requested to-many relations (`details`).

```java
package com.example.northwind.order;

import com.example.northwind.customer.CustomerResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.Hibernate;

record OrderResponse(
        Integer id,
        LocalDate orderDate,
        LocalDate shippedDate,
        BigDecimal freight,
        OrderStatus status,
        CustomerResponse customer,
        List<Line> details) {

    static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderDate(),
                order.getShippedDate(),
                order.getFreight(),
                order.getStatus(),
                order.getCustomer() != null && Hibernate.isInitialized(order.getCustomer())
                        ? CustomerResponse.from(order.getCustomer())
                        : null,
                Hibernate.isInitialized(order.getDetails())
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.Hibernate;

public record CustomerResponse(
        String id,
        String companyName,
        String contactName,
        String country,
        String city,
        List<Placed> orders,
        List<Placed> shippedOrders) {

    public static CustomerResponse from(Customer customer) {
        Address address = customer.getAddress();
        return new CustomerResponse(
                customer.getId(),
                customer.getCompanyName(),
                customer.getContactName(),
                address.getCountry(),
                address.getCity(),
                Hibernate.isInitialized(customer.getOrders())
                        ? customer.getOrders().stream().map(Placed::from).toList()
                        : null,
                Hibernate.isInitialized(customer.getShippedOrders())
                        ? customer.getShippedOrders().stream().map(Placed::from).toList()
                        : null);
    }

    public record Placed(Integer id, LocalDate orderDate, BigDecimal freight) {

        static Placed from(Order order) {
            return new Placed(order.getId(), order.getOrderDate(), order.getFreight());
        }
    }
}
```

`FreightTotals.java`: a method of your own for sums, described in [Sums and groupings](/en/totals). The HTTP request of this page does not use it.

```java
package com.example.northwind.order;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

interface FreightTotals {

    Map<String, BigDecimal> freightByCustomer(Specification<Order> where);
}
```

`OrderRepository.java`: the method `declaration()` says what the URL may ask, once ([Declaration](/en/declare)); it is found thanks to the entity of the `query` parameter.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;
import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;
import static io.github.josiasmk.querybuilder.jpa.Jpa.hibernateFilter;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order>, FreightTotals {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return QueryDeclaration.of(Jpa.model(Order.class))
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

`QueryExceptionHandler.java`: turns a rejected URL into a 400 or 422 response (see [Exceptions](/en/validate)).

```java
package com.example.northwind.system;

import io.github.josiasmk.querybuilder.error.QueryException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class QueryExceptionHandler {

    @ExceptionHandler(QueryException.class)
    ProblemDetail handle(QueryException exception) {
        // the HTTP status of the exception: 400 or 422
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        // the parameter of the URL that is refused
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

The entities (`Order`, `OrderDetail`, `Customer`, …) are plain JPA classes, shown in [The example model](/en/model). The test data is `db/data.sql`. The customers have a sort of their own and a to-many relation limited to the shipped orders (`CustomerRepository`, `Customer`).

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
| `/orders?include=media` | 400, relation missing from `declaration()` |
| `/orders?sort=created_at` | 400, sort missing from `declaration()` |
| `/orders?filter[order_date][gte]=yesterday` | 422 on `filter.order_date` |
| `/orders?filter[status]=LOST` | 422 on `filter.status` |
| `/orders?paginate=500` | 50 rows at most (`max-page-size`) |
| `/orders/2?include=customer` | the order with its customer |
| `/orders/99` | 404 |
