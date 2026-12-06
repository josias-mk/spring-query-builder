# Getting started with jOOQ

This page completes [Getting started](/en/start) for a Spring Boot application that writes its queries with jOOQ. It goes to the first response and follows the Northwind example: a shop, its customers and their orders.

## 1. Add the dependency

::: warning
Version 0.1.0 is not published on Maven Central yet.
:::

With Gradle:

```kotlin
dependencies {
    implementation("io.github.mk-josias:query-builder-jooq:0.1.0")
    implementation("io.github.mk-josias:query-builder-web:0.1.0")
}
```

With Maven:

```xml
<dependency>
    <groupId>io.github.mk-josias</groupId>
    <artifactId>query-builder-jooq</artifactId>
    <version>0.1.0</version>
</dependency>
<dependency>
    <groupId>io.github.mk-josias</groupId>
    <artifactId>query-builder-web</artifactId>
    <version>0.1.0</version>
</dependency>
```

`query-builder-jooq` translates the URL for jOOQ; `query-builder-web` gives the read query to the controller, and does not bring JPA. The jOOQ module needs Java 21, like jOOQ 3.21. Your application already has `spring-boot-starter-webmvc` and `spring-boot-starter-jooq`.

## 2. Turn the library on

Add `@EnableUrlQuerySupport` on the class of your application. It is what lets your controller receive the already read URL, at step 4.

```java
package com.example.northwind;

import io.github.mkjosias.querybuilder.web.EnableUrlQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableUrlQuerySupport
public class NorthwindApplication {}
```

## 3. Write what the URL may ask

The repository is a class of yours. It keeps the declaration in a `urlQuery()` method that carries a name, and the jOOQ query. Paths follow the columns and foreign keys of the table: see [What the URL may ask with jOOQ](/en/declare-jooq).

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import io.github.mkjosias.querybuilder.jooq.Translator;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;
import org.springframework.stereotype.Repository;

@Repository
class OrderRepository {

    private final DSLContext dsl;
    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderRepository(DSLContext dsl) {
        this.dsl = dsl;
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration("orders")
    UrlQueryDeclaration<Record> urlQuery() {
        // the paths follow the columns and foreign keys of the table orders
        return UrlQuery.of(Jooq.model(orders))
                // allows filter[status]=SHIPPED and filter[country]=France
                .filterables(bind("status"), bind("country", "customer.country"))
                // allows sort=order_date and sort=-order_date
                .sortables(bind("order_date"))
                // allows include=customer
                .includables(bind("customer"))
                .build();
    }

    Result<Record> findAll(ParsedQuery<Record> query, int size) {
        Translator<Record> translator = Translator.of(query);
        // columns = what to read, with the relations asked by include; filters = filters of the URL; orderBy = sort of the URL
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }
}
```

The client may now write `filter[status]`, `filter[country]`, `sort=order_date` and `include=customer`. Any other name is rejected.

## 4. Receive the read URL in the controller

The `@Declaration("orders")` parameter picks the declaration of the repository by its name. With jOOQ, every table gives the same `Record` type: the name is what tells them apart.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.Declaration;
import java.util.List;
import org.jooq.Record;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    private final OrderRepository orders;

    OrderController(OrderRepository orders) {
        this.orders = orders;
    }

    @GetMapping("/orders")
    // @Declaration("orders") picks the declaration named orders, the method urlQuery() of the repository
    List<OrderResponse> index(@Declaration("orders") ParsedQuery<Record> query) {
        return orders.findAll(query, 20).map(row -> OrderResponse.from(row, query));
    }
}
```

## 5. Choose what the API returns

`OrderResponse` reads the row jOOQ returns. A relation requested by `include` is a column filled with `multiset`; `query.includes("customer")` says whether the client requested it.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.jooq.Record;
import org.jooq.Result;

record OrderResponse(Integer id, LocalDate orderDate, BigDecimal freight, String status, CustomerResponse customer) {

    record CustomerResponse(String id, String companyName, String city) {}

    static OrderResponse from(Record row, ParsedQuery<Record> query) {
        CustomerResponse customer = null;
        // only if the URL has include=customer
        if (query.includes("customer")) {
            // the relation is a column of the row, filled with several rows by multiset
            Result<?> customers = row.get("customer", Result.class);
            customer = customers.isEmpty() ? null : new CustomerResponse(
                    customers.get(0).get("id", String.class),
                    customers.get(0).get("company_name", String.class),
                    customers.get(0).get("city", String.class));
        }
        return new OrderResponse(
                row.get("id", Integer.class),
                row.get("order_date", LocalDate.class),
                row.get("freight", BigDecimal.class),
                row.get("status", String.class),
                customer);
    }
}
```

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
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

It is the same handler as with JPA: the library throws a `UrlQueryException`, which carries the HTTP code and the parameter at fault. **400**: the name is not in your declaration. **422**: the name is allowed, but the value cannot be read.

## The result

The client writes:

```
GET /orders?filter[status]=SHIPPED&filter[country]=France&sort=-order_date&include=customer
```

The controller returns orders 8, 7 and 3, from newest to oldest, each with its customer:

```
OrderResponse[id=8, orderDate=2026-05-02, freight=45.30, status=SHIPPED, customer=CustomerResponse[id=FRUIT, companyName=100% Fruit_Market, city=Lyon]]
OrderResponse[id=7, orderDate=2026-04-10, freight=22.00, status=SHIPPED, customer=CustomerResponse[id=FRUIT, companyName=100% Fruit_Market, city=Lyon]]
OrderResponse[id=3, orderDate=2026-02-20, freight=12.50, status=SHIPPED, customer=CustomerResponse[id=BONAP, companyName=Bon app', city=Marseille]]
```

These lines come from a real run on PostgreSQL; Spring then puts the rows into JSON.

## What next

Each concept page has its jOOQ version: [Filters](/en/filters), [Sorts with jOOQ](/en/sorts-jooq), [Relations with jOOQ](/en/relations-jooq), [Columns with jOOQ](/en/columns-jooq), [Computations with jOOQ](/en/computations-jooq).
