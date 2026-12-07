# Getting started with JPA

For a Spring Boot application that already has its JPA entities, the steps go from adding the dependency to the first response of the API, with the Northwind example of the GitHub repository `josias-mk/spring-query-builder`. The steps shared by JPA and jOOQ are in [Getting started](/en/start).

## 1. Add the dependency

With Gradle:

```kotlin
dependencies {
    implementation("io.github.josias-mk:query-builder-jpa:0.2.0")
    implementation("io.github.josias-mk:query-builder-web:0.2.0")
}
```

With Maven:

```xml
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-jpa</artifactId>
    <version>0.2.0</version>
</dependency>
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-web</artifactId>
    <version>0.2.0</version>
</dependency>
```

`query-builder-jpa` gives you the condition and the order for Spring Data JPA; `query-builder-web` brings `query` into your controller. Your application already has `spring-boot-starter-webmvc` and `spring-boot-starter-data-jpa`.

## 2. Turn the library on

Add `@EnableQuerySupport` to your application class. This is what lets your controller receive the URL already read, in step 4.

```java
package com.example.northwind;

import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableQuerySupport
public class NorthwindApplication {}
```

## 3. Write what the URL is allowed to ask

Add a `declaration()` method to your repository. It holds three parts: `filterables`, `sortables` and `includables`.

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
                // allows sort=order_date and sort=-order_date
                .sortables(
                        bind("order_date"))
                // allows include=customer
                .includables(
                        bind("customer"))
                .build();
    }
}
```

- `filterables` lists the filters the client may write in `filter[…]`.
  - `bind("status")` allows `filter[status]=SHIPPED`. The value is compared with the `status` field of the order.
  - `bind("country", "customer.address.country")` allows `filter[country]=France`. The client writes `country`, and the value is compared with the country of the address of the customer of the order. The dots go from one entity to the next.
- `sortables` lists the sorts the client may write in `sort`. `bind("order_date")` allows `sort=order_date` (oldest first) and `sort=-order_date` (newest first). The name `order_date` stands for the `orderDate` field of the order.
- `includables` lists the relations the client may have loaded with `include`. `bind("customer")` allows `include=customer`.

Everything else is rejected. For example, `filter[debtor]=57` gives a 400 error, because `debtor` is not in `filterables`.

The type returned by the method, `QueryDeclaration<Order, Query<Order>>`, says two things: the entity (`Order`) and the type of the read query (`Query<Order>`). The second follows `Jpa.model(Order.class)`: it is the type your controller will receive in step 4.

You have nothing else to wire. Your controller, in the next step, asks for `Order`s. The URL is then read with the `declaration()` method of the repository of `Order`, `OrderRepository`.

The `OrderRepository` repository extends `JpaSpecificationExecutor<Order>`, a Spring Data interface. It adds the methods `findAll(specification, page)`, which returns a page of orders, and `findOne(specification)`, which returns an `Optional<Order>`: the order found, or nothing. The library imposes no other interface on the repository.

## 4. Receive the read URL, then read the database

The controller receives the already read URL and passes it to a service. It talks neither to the database nor to Spring Data.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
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
}
```

- `query` is the URL of the call, already read and checked against the declaration `declaration()`. Its type, `Query<Order>`, follows the declaration: it is written with `Jpa.model(Order.class)`, so the read query gives the pieces of Spring Data JPA. If you write the `Query` of the jOOQ module here, the application does not start. If the URL asks for something not allowed, your `index` method is not called: an exception is thrown before (step 6).
- `pageable` does not come from the library: Spring Data reads `page` and `size` in the URL itself.

The service takes the condition from `query`, reads the database and builds the response, in a read-only transaction:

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

- The service calls `orders.findAll(query.specification(), page)`. `orders` is the repository of the orders. `query.specification()` is the Spring Data `Specification`. It adds to the SQL query of `findAll` what the library read in the URL: the condition (`filter[country]=France`: the orders whose customer is in France), the `ORDER BY` of the sort (`sort=-order_date`: the newest order first) and the `JOIN` of the requested customer (`include=customer`). `findAll` returns the matching page of orders.
- Spring Data also fills `pageable` with the `sort` parameter of the URL, without checking it. For `GET /orders?sort=-order_date`, `pageable` asks for a sort on a field named `-order_date`, which does not exist in `Order`: `findAll` fails. `PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())` creates a page with only the number and the size. The sort comes from `query.specification()`, which the library read and checked against the declaration.
- `orders.findAll(…)` is the Spring Data method. It writes the SQL query with the condition, the order and the page, and runs it.

### Outside a controller

The `query` parameter exists only in a controller. In a scheduled job, or in a Spring functional route (where `request.params()` gives the parameters), you read the URL yourself: `read(…)` takes a map, each name with its list of values, and returns the `Query` of your tool.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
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
        Query<Order> query = orders.declaration().read(Map.of(
                "filter[status]", List.of("SHIPPED"),
                "sort", List.of("order_date")));
        return orders.findAll(query.specification(), PageRequest.of(0, 20)).map(Order::getId).toList();
    }
}
```

`read` rejects exactly as for an HTTP call: `Map.of("filter[debtor]", List.of("1"))` would be rejected with a 400 error, because `debtor` is not declared. Outside the web module, nothing checks the declaration at startup: call `Jpa.validate(orders.declaration(), entityManagerFactory.getMetamodel())` yourself.

## 5. Choose what the API sends back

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

The response does not look at the URL: it looks at what the entity holds. `Hibernate.isInitialized(order.getCustomer())` tells whether the customer is loaded. With `include=customer`, `findAll` loads it in the same SQL query as the orders. Without `include`, the entity keeps only an empty reference: reading the name would run one more query, or fail if the transaction is over. The response then puts `null` instead of the name. `order.getCustomer() != null` covers an order without a customer.

With `include=customer`, the query of the page joins the customer: an order has a single customer, so each order arrives with its customer, in a single SQL query. A to-many relation links an order to several elements: `details` are the lines of an order. The `details` are not joined: they are loaded in one more query, right after the page. See [Relations](/en/relations-jpa).

## 6. Answer when the URL is rejected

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

When the URL asks for something not allowed, a `QueryException` is thrown. It carries the HTTP status to send and the rejected parameter. This handler turns it into a JSON response in Spring's standard `ProblemDetail` format.

- **400**: the client asks for a name that is not in your declaration.
- **422**: the name is allowed, but the value cannot be read, for example a badly written date.

## The result

The client asks for a page of two orders:

```
GET /orders?filter[country]=France&sort=-order_date&include=customer&size=2
```

The API answers:

```json
{
  "content": [
    {
      "id": 12,
      "orderDate": "2026-07-15",
      "status": "NEW",
      "customer": "Bon app'"
    },
    {
      "id": 9,
      "orderDate": "2026-05-20",
      "status": "NEW",
      "customer": "100% Fruit_Market"
    }
  ],
  "empty": false,
  "first": true,
  "last": false,
  "number": 0,
  "numberOfElements": 2,
  "pageable": {
    "offset": 0,
    "pageNumber": 0,
    "pageSize": 2,
    "paged": true,
    "sort": {
      "empty": false,
      "sorted": true,
      "unsorted": false
    },
    "unpaged": false
  },
  "size": 2,
  "sort": {
    "empty": false,
    "sorted": true,
    "unsorted": false
  },
  "totalElements": 6,
  "totalPages": 3
}
```

French customers have 6 orders. The page shows the two newest, each with the name of its customer. Everything after `content` is written by Spring Data, not by the library.

The same files also give these responses:

| URL | Response |
|---|---|
| `/orders?filter[country]=France&sort=-order_date` | the same orders, with `"customer": null` |
| `/orders?filter[country]=France&sort=-order_date&include=customer&size=2&page=1` | the next page: orders 8 and 7 |
| `/orders?filter[debtor]=57` | 400 |
| `/orders?sort=freight` | 400 |
| `/orders?include=details` | 400 |

The 400 response to `filter[debtor]=57`:

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: country, status","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

The message gives the client the list of allowed filters.

