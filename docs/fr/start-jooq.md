# Démarrer avec jOOQ

Cette page complète [Démarrer](/fr/start) pour une application Spring Boot qui écrit ses requêtes avec jOOQ. Elle va jusqu'à la première réponse et suit l'exemple Northwind : une boutique, ses clients et leurs commandes.

## 1. Ajouter la dépendance

::: warning
La version 0.1.0 n'est pas encore publiée sur Maven Central.
:::

Avec Gradle :

```kotlin
dependencies {
    implementation("io.github.josias-mk:query-builder-jooq:0.1.0")
    implementation("io.github.josias-mk:query-builder-web:0.1.0")
}
```

Avec Maven :

```xml
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-jooq</artifactId>
    <version>0.1.0</version>
</dependency>
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-web</artifactId>
    <version>0.1.0</version>
</dependency>
```

`query-builder-jooq` traduit l'URL pour jOOQ ; `query-builder-web` donne la requête lue au contrôleur, et n'apporte pas JPA. Le module jOOQ demande Java 21, comme jOOQ 3.21. Ton application a déjà `spring-boot-starter-webmvc` et `spring-boot-starter-jooq`.

## 2. Activer la bibliothèque

Ajoute `@EnableUrlQuerySupport` sur la classe de ton application. C'est ce qui permet à ton contrôleur de recevoir l'URL déjà lue, à l'étape 4.

```java
package com.example.northwind;

import io.github.mkjosias.querybuilder.web.EnableUrlQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableUrlQuerySupport
public class NorthwindApplication {}
```

## 3. Écrire ce que l'URL a le droit de demander

Le dépôt est une classe à toi. Elle garde la déclaration dans une méthode `urlQuery()` qui porte un nom, et la requête jOOQ. Les chemins suivent les colonnes et les clés étrangères de la table : voir [Ce que l'URL peut demander avec jOOQ](/fr/declare-jooq).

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

Le client peut maintenant écrire `filter[status]`, `filter[country]`, `sort=order_date` et `include=customer`. Tout autre nom est refusé.

## 4. Recevoir l'URL lue dans le contrôleur

Le paramètre `@Declaration("orders")` choisit la déclaration du dépôt par son nom. Avec jOOQ, toutes les tables donnent le même type `Record` : c'est le nom qui les distingue.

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

## 5. Choisir ce que l'API renvoie

`OrderResponse` lit la ligne que jOOQ rend. Une relation demandée par `include` est une colonne remplie avec `multiset` ; `query.includes("customer")` dit si le client l'a demandée.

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

## 6. Répondre quand l'URL est refusée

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

C'est le même gestionnaire qu'avec JPA : la bibliothèque lève une `UrlQueryException`, qui porte le code HTTP et le paramètre en faute. **400** : le nom n'est pas dans ta déclaration. **422** : le nom est permis, mais la valeur ne se lit pas.

## Le résultat

Le client écrit :

```
GET /orders?filter[status]=SHIPPED&filter[country]=France&sort=-order_date&include=customer
```

Le contrôleur rend les commandes 8, 7 et 3, de la plus récente à la plus ancienne, chacune avec son client :

```
OrderResponse[id=8, orderDate=2026-05-02, freight=45.30, status=SHIPPED, customer=CustomerResponse[id=FRUIT, companyName=100% Fruit_Market, city=Lyon]]
OrderResponse[id=7, orderDate=2026-04-10, freight=22.00, status=SHIPPED, customer=CustomerResponse[id=FRUIT, companyName=100% Fruit_Market, city=Lyon]]
OrderResponse[id=3, orderDate=2026-02-20, freight=12.50, status=SHIPPED, customer=CustomerResponse[id=BONAP, companyName=Bon app', city=Marseille]]
```

Ces lignes viennent d'une exécution réelle sur PostgreSQL ; Spring met ensuite les lignes en JSON.

## Et ensuite

Chaque page de concept a sa version jOOQ : [Filtres](/fr/filters), [Tris avec jOOQ](/fr/sorts-jooq), [Relations avec jOOQ](/fr/relations-jooq), [Colonnes avec jOOQ](/fr/columns-jooq), [Calculs avec jOOQ](/fr/computations-jooq).
