# A complete example with jOOQ

In Northwind, a client of the API reads the first page, of two orders, of the orders of the French customers whose freight is above 20, newest first, with the customer of each order:

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date
```

The API returns orders 12 and 8, each with its customer. Here are the five files this request goes through, in order.

`NorthwindApplication.java`: one annotation turns the library on.

```java
package com.example.northwind;

import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableQuerySupport
public class NorthwindApplication {}
```

`OrderController.java`: the `query` parameter is the result of reading the URL. The page is two rows.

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
        return orders.findAll(query, 2).map(OrderResponse::from);
    }
}
```

`OrderRepository.java`: the declaration of what the URL may ask, and the jOOQ query that uses `query`.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;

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
                // allows filter[status]=SHIPPED, filter[country]=France, and filter[freight] with only equality and gt
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("country", "customer.country"),
                        bind("freight").operators(GREATER_THAN))
                // allows sort=order_date and sort=freight, with - for the reverse
                .sortables(bind("order_date"), bind("freight"))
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

`OrderResponse.java`: what the API sends. The `customer` relation is read only if the row holds the column.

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
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

## What the API answers

| HTTP request | Response |
|---|---|
| `/orders?filter[status]=SHIPPED&filter[country]=France&sort=-order_date&include=customer` | orders 8, 7 and 3, each with its customer |
| `/orders?filter[country]=France` | the orders of the French customers (the filter goes through the foreign key `customer`) |
| `/orders?filter[debtor]=57` | 400, unknown filter |
| `/orders?filter[freight][lt]=5` | 400, comparison not allowed for the freight |
| `/orders?include=media` | 400, relation absent from the declaration |
| `/orders?sort=created_at` | 400, sort absent from the declaration |
| `/orders?filter[order_date][gte]=hier` | 422 on `filter.order_date` |

The 400 and 422 rejections are explained in [Exceptions](/en/validate).
