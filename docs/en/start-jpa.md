# Getting started with JPA

This page completes [Getting started](/en/start) for a Spring Boot application that already has its JPA entities. It goes to the first response and follows the Northwind example of the GitHub repository.

## 1. Add the dependency

::: warning
Version 0.1.0 is not published on Maven Central yet.
:::

With Gradle:

```kotlin
dependencies {
    implementation("io.github.mk-josias:query-builder-jpa:0.1.0")
    implementation("io.github.mk-josias:query-builder-web:0.1.0")
}
```

With Maven:

```xml
<dependency>
    <groupId>io.github.mk-josias</groupId>
    <artifactId>query-builder-jpa</artifactId>
    <version>0.1.0</version>
</dependency>
<dependency>
    <groupId>io.github.mk-josias</groupId>
    <artifactId>query-builder-web</artifactId>
    <version>0.1.0</version>
</dependency>
```

`query-builder-jpa` translates the URL for Spring Data JPA; `query-builder-web` gives the read query to the controller. Your application already has `spring-boot-starter-webmvc` and `spring-boot-starter-data-jpa`.

## 2. Turn the library on

Add `@EnableUrlQuerySupport` to your application class. This is what lets your controller receive the URL already read, in step 4.

```java
package com.example.northwind;

import io.github.mkjosias.querybuilder.web.EnableUrlQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableUrlQuerySupport
public class NorthwindApplication {}
```

## 3. Write what the URL is allowed to ask

Add a `urlQuery()` method to your repository. It holds three parts: `filterables`, `sortables` and `includables`.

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

You have nothing else to wire. Your controller, in the next step, asks for `Order`s. The library then looks for the repository of `Order`, `OrderRepository`, and calls its `urlQuery()` method.

`JpaSpecificationExecutor<Order>` gives the repository the Spring Data method `findAll(condition, page)`, which step 4 needs.

## 4. Receive the read URL, then read the database

The controller receives the already read URL and passes it to a service. It talks neither to the database nor to Spring Data.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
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
    Page<OrderResponse> index(ParsedQuery<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

- `query` is the URL of the call, already read and checked against the declaration `urlQuery()`. If the URL asks for something not allowed, your `index` method is not called: the library throws an exception before (step 6).
- `pageable` does not come from the library: Spring Data reads `page` and `size` in the URL itself.

The service translates the URL for Spring Data, reads the database and builds the response, in a read-only transaction:

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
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

    Page<OrderResponse> search(ParsedQuery<Order> query, Pageable pageable) {
        // the page number and size of Spring Data, with the sort of the URL
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        // the filters of the URL are the condition of findAll
        return orders.findAll(Translator.of(query).filters(), pageRequest).map(order -> OrderResponse.from(order, query));
    }
}
```

- `Translator.of(query).filters()` is the condition, here "the country of the customer is France". It is a Spring Data `Specification`.
- `Translator.of(query).sort()` is the order, here "order date, newest first". It is a Spring Data `Sort`.
- We keep the page number and the size of `pageable`, and give it the order of `query`, because `query` is what checked the `sort` parameter.
- `orders.findAll(…)` is the Spring Data method. It writes the SQL query with the condition, the order and the page, and runs it.

## 5. Choose what the API sends back

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import java.time.LocalDate;

record OrderResponse(Integer id, LocalDate orderDate, OrderStatus status, String customer) {

    static OrderResponse from(Order order, ParsedQuery<Order> query) {
        // true only if the URL has include=customer
        boolean withCustomer = query.includes("customer") && order.getCustomer() != null;
        return new OrderResponse(
                order.getId(),
                order.getOrderDate(),
                order.getStatus(),
                withCustomer ? order.getCustomer().getCompanyName() : null);
    }
}
```

`query.includes("customer")` tells whether the client of the API asked for `include=customer`. With it, the library loads the customer in the same SQL query as the orders. Without it, the response puts `null` instead of the name, and the customer is never read.

## 6. Answer when the URL is rejected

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

When the URL asks for something not allowed, the library throws a `UrlQueryException`. It carries the HTTP status to send and the parameter at fault. This handler turns it into a JSON response in Spring's standard `ProblemDetail` format.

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

