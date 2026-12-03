# A complete example

The Northwind application of the repository (`examples/northwind`) sells goods to customers. A client opens the second page of the shipped orders, newest first, with the customer of each order. Every file of the `order` folder, in the order the request goes through them. The other folders (`customer`, `employee`, `product`) follow the same pattern.

```
GET /orders?filter[status]=SHIPPED&include=customer&sort=-order_date&paginate=3&page=2
  │
  1. application.properties    Spring reads page and paginate
  2. NorthwindApplication      registers the argument of the library
  3. OrderController           the argument `query` holds where() and sort()
  4. UrlQueryExceptionHandler  a refused URL becomes a 400 or 422 answer
  5. OrderRepository           urlQuery() declares what the URL may ask; findAll(where, pageRequest) of Spring Data
```

`application.properties`: Spring reads `?paginate=3&page=2`. The other lines configure the database of the example.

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

`NorthwindApplication.java`: one annotation registers the argument of `query-builder-web` (see [Spring MVC](/en/spring-mvc)).

```java
package com.example.northwind;

import io.github.mkjosias.querybuilder.web.EnableUrlQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableUrlQuerySupport
public class NorthwindApplication {}
```

`OrderController.java`: the argument `JpaParsedQuery<Order> query` is the reading of the URL of each request. The declaration of what the URL may ask is not here: it is the method `urlQuery()` of the repository, below ([Spring MVC](/en/spring-mvc) lists the other places).

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    private final OrderRepository orders;
    private final EntityManager entityManager;

    OrderController(OrderRepository orders, EntityManager entityManager) {
        this.orders = orders;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    @GetMapping("/orders")
    Page<OrderResponse> index(JpaParsedQuery<Order> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
        return query.withHibernateFilters(
                entityManager, () -> orders.findAll(query.where(), pageRequest).map(OrderResponse::from));
    }

    @Transactional(readOnly = true)
    @GetMapping("/orders/{id}")
    ResponseEntity<OrderResponse> show(@PathVariable int id, JpaParsedQuery<Order> query) {
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return query.withHibernateFilters(entityManager, () -> orders.findOne(query.where().and(thisOne))
                .map(OrderResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build()));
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

    @Override
    public Place convert(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
        return new Place(parts[0], parts[1]);
    }

    @Override
    public void validate(Place place) {
        if (place.country().isBlank() || place.city().isBlank()) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
    }

    @Override
    public Specification<Order> condition(Place place) {
        return (order, query, cb) -> cb.and(
                cb.equal(order.get("customer").get("address").get("country"), place.country()),
                cb.equal(order.get("customer").get("address").get("city"), place.city()));
    }
}
```

`OrderResponse.java` and `CustomerResponse.java`: what the API sends. A relation that nobody asked for is not loaded, so it is left out (`Hibernate.isInitialized`); with `include=customer` it is there.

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
                Hibernate.isInitialized(order.getCustomer()) && order.getCustomer() != null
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
        String id, String companyName, String contactName, String country, String city, List<Placed> orders) {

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
                        : null);
    }

    public record Placed(Integer id, LocalDate orderDate, BigDecimal freight) {

        static Placed from(Order order) {
            return new Placed(order.getId(), order.getOrderDate(), order.getFreight());
        }
    }
}
```

`OrderRepository.java`: the method `urlQuery()` declares what the URL may ask, once ([Declare what the URL may ask](/en/declare)); the library finds it by the entity of the argument.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.anyMatch;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.custom;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.hibernateFilter;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.includable;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default JpaUrlQuery<Order> urlQuery() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return JpaUrlQuery.of(Order.class)
                .filterable(
                        bind("status"),
                        bind("order_date"),
                        bind("shipped_date"),
                        bind("freight").operators(GREATER_THAN),
                        bind("country", "customer.address.country"),
                        bind("city", "customer.address.city"),
                        bind("customer", "customer.id").separator(";"),
                        anyMatch("search", contains("customer.companyName"), contains("employee.lastName")),
                        custom("place", new PlaceFilter()),
                        custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped)),
                        hibernateFilter("min_freight", "minFreight"))
                .sortable(
                        bind("freight"),
                        bind("order_date"),
                        bind("company", "customer.companyName"))
                .selectable(
                        bind("id"),
                        bind("order_date"),
                        bind("shipped_date"),
                        bind("freight"),
                        bind("status"))
                .includable(
                        bind("customer"),
                        bind("details"),
                        bind("details_product", "details.product"),
                        includable.count("details_count", "details"),
                        includable.sum("quantity_total", "details.quantity"))
                .selectable("customer",
                        bind("id"),
                        bind("company_name", "companyName"))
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
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

The entities (`Order`, `OrderDetail`, `Customer`, …) are plain JPA classes: see `examples/northwind/src/main/java/com/example/northwind`. The test data is `db/data.sql`. The customers declare a sort and a relation of their own (`CustomerController`).

## What the API answers

| Request | Answer |
|---|---|
| `/orders?filter[status]=SHIPPED&include=customer&sort=-order_date&paginate=3&page=2` | orders 7, 5 and 3, newest first, with their customer; 8 shipped orders in all |
| `/orders?include=details&sort=order_date` | each order of the page with its lines, loaded by the same query |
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
| `/orders?filter[freight][lt]=5` | 400, comparison not declared for the freight |
| `/orders?include=media` | 400, relation not declared |
| `/orders?sort=created_at` | 400, sort not declared |
| `/orders?filter[order_date][gte]=yesterday` | 422 on `filter.order_date` |
| `/orders?filter[status]=LOST` | 422 on `filter.status` |
| `/orders?paginate=500` | 50 rows at most (`max-page-size`) |
| `/orders/2?include=customer` | the order with its customer |
| `/orders/99` | 404 |
