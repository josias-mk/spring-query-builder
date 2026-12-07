# Un exemple complet avec jOOQ

Dans Northwind, un client de l'API lit la première page, de deux commandes, des commandes des clients français dont les frais de port dépassent 20, les plus récentes d'abord, avec le client de chaque commande :

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date
```

L'API rend les commandes 12 et 8, chacune avec son client. Voici les cinq fichiers que cette requête traverse, dans l'ordre.

`NorthwindApplication.java` : une annotation active la bibliothèque.

```java
package com.example.northwind;

import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableQuerySupport
public class NorthwindApplication {}
```

`OrderController.java` : le paramètre `query` est le résultat de la lecture de l'URL. La page est de deux lignes.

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

`OrderRepository.java` : la déclaration de ce que l'URL peut demander, et la requête jOOQ qui utilise `query`.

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

`OrderResponse.java` : ce que l'API envoie. La relation `customer` est lue seulement si la ligne contient la colonne.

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

`QueryExceptionHandler.java` : transforme une URL refusée en réponse 400 ou 422 (voir [Exceptions](/fr/validate)).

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

## Ce que l'API répond

| Requête HTTP | Réponse |
|---|---|
| `/orders?filter[status]=SHIPPED&filter[country]=France&sort=-order_date&include=customer` | les commandes 8, 7 et 3, chacune avec son client |
| `/orders?filter[country]=France` | les commandes des clients français (le filtre traverse la clé étrangère `customer`) |
| `/orders?filter[debtor]=57` | 400, filtre inconnu |
| `/orders?filter[freight][lt]=5` | 400, comparaison non permise pour les frais de port |
| `/orders?include=media` | 400, relation absente de la déclaration |
| `/orders?sort=created_at` | 400, tri absent de la déclaration |
| `/orders?filter[order_date][gte]=hier` | 422 sur `filter.order_date` |

Les refus 400 et 422 sont expliqués dans [Exceptions](/fr/validate).
