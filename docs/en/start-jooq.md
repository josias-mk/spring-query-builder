# Getting started with jOOQ

For a Spring Boot application that writes its queries with jOOQ, the steps go from adding the dependency to the first response of the API, with the Northwind example of the GitHub repository `josias-mk/spring-query-builder`: a shop, its customers and their orders. The steps shared by JPA and jOOQ are in [Getting started](/en/start).

## 1. Add the dependency

With Gradle:

```kotlin
dependencies {
    implementation("io.github.josias-mk:query-builder-jooq:0.2.0")
    implementation("io.github.josias-mk:query-builder-web:0.2.0")
}
```

With Maven:

```xml
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-jooq</artifactId>
    <version>0.2.0</version>
</dependency>
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-web</artifactId>
    <version>0.2.0</version>
</dependency>
```

`query-builder-jooq` gives you the columns, the condition and the order for jOOQ; `query-builder-web` brings `query` into your controller, without JPA. The jOOQ module needs Java 21, like jOOQ 3.21. Your application already has `spring-boot-starter-webmvc` and `spring-boot-starter-jooq`.

## 2. Turn the library on

Add `@EnableQuerySupport` on the class of your application. It is what lets your controller receive the already read URL, at step 4.

```java
package com.example.northwind;

import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableQuerySupport
public class NorthwindApplication {}
```

## 3. Write what the URL may ask

With jOOQ, the repository is a class you write. It contains the declaration, in the `declaration()` method marked `@Declaration("orders")`, and the jOOQ query. Paths follow the columns and foreign keys of the table: see [Declaration with jOOQ](/en/declare-jooq).

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jooq.Jooq;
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
    QueryDeclaration<Record, Query<Record>> declaration() {
        // the paths follow the columns and foreign keys of the table orders
        return QueryDeclaration.of(Jooq.model(orders))
                // allows filter[status]=SHIPPED and filter[country]=France
                .filterables(bind("status"), bind("country", "customer.country"))
                // allows sort=order_date and sort=-order_date
                .sortables(bind("order_date"))
                // allows include=customer
                .includables(bind("customer"))
                .build();
    }

    Result<Record> findAll(Query<Record> query, int size) {
        // selects = what to read, with the relations asked by include; filters = filters of the URL; orders = sort of the URL
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }
}
```

The client may now write `filter[status]`, `filter[country]`, `sort=order_date` and `include=customer`. Any other name is rejected.

The type returned by `declaration()`, `QueryDeclaration<Record, Query<Record>>`, says two things: the type of the rows (`Record`) and the type of the read query (`Query<Record>`). The second follows `Jooq.model(orders)`: it is the type your controller will receive in step 4, and `findAll` uses it to write the query (`query.selects()`, `query.filters()`, `query.orders()`).

## 4. Receive the read URL in the controller

The `@Declaration("orders")` parameter picks the declaration of the repository by its name. With jOOQ, every table gives the same `Record` type: the name is what tells them apart.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.Declaration;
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
    // @Declaration("orders") picks the declaration named orders, the method declaration() of the repository
    List<OrderResponse> index(@Declaration("orders") Query<Record> query) {
        return orders.findAll(query, 20).map(OrderResponse::from);
    }
}
```

### Outside a controller

The `query` parameter exists only in a controller. In a scheduled job, or in a Spring functional route (where `request.params()` gives the parameters), you read the URL yourself: `read(…)` takes a map, each name with its list of values, and returns the `Query` of your tool.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;
import org.springframework.stereotype.Component;

@Component
class ShippedOrdersReport {

    private final DSLContext dsl;
    private final Table<Record> orders;
    private final QueryDeclaration<Record, Query<Record>> declaration;

    @SuppressWarnings("unchecked")
    ShippedOrdersReport(DSLContext dsl) {
        this.dsl = dsl;
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
        // built once: a declaration does not change
        this.declaration = QueryDeclaration.of(Jooq.model(orders))
                .filterables(bind("status"))
                .sortables(bind("order_date"))
                .build();
    }

    Result<Record> shipped() {
        // no HTTP request here: the parameters of the URL are written in code
        Query<Record> query = declaration.read(Map.of(
                "filter[status]", List.of("SHIPPED"),
                "sort", List.of("-order_date")));
                return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(20).fetch();
    }
}
```

`read` rejects exactly as for an HTTP call: `Map.of("filter[debtor]", List.of("1"))` would be rejected with a 400 error, because `debtor` is not declared.

## 5. Choose what the API returns

`OrderResponse` reads the row jOOQ returns. A relation requested by `include` is a column filled with `multiset`. The response looks at the row, not at the URL: `row.field("customer")` returns `null` when the column is not in the row.

```java
package com.example.northwind.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.jooq.Record;
import org.jooq.Result;

record OrderResponse(Integer id, LocalDate orderDate, BigDecimal freight, String status, CustomerResponse customer) {

    record CustomerResponse(String id, String companyName, String city) {}

    static OrderResponse from(Record row) {
        CustomerResponse customer = null;
        // the column customer is in the row only if the URL has include=customer
        if (row.field("customer") != null) {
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

import io.github.josiasmk.querybuilder.error.QueryException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class QueryExceptionHandler {

    @ExceptionHandler(QueryException.class)
    ProblemDetail handle(QueryException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

When the URL asks for something not allowed, a `QueryException` is thrown, with the HTTP code and the rejected parameter; this handler turns it into a response. **400**: the name is not in your declaration. **422**: the name is allowed, but the value cannot be read.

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
