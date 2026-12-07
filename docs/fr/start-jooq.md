# Démarrer avec jOOQ

Pour une application Spring Boot qui écrit ses requêtes avec jOOQ, les étapes vont de l'ajout de la dépendance à la première réponse de l'API, avec l'exemple Northwind du dépôt GitHub `josias-mk/spring-query-builder` : une boutique, ses clients et leurs commandes. Les étapes communes à JPA et à jOOQ sont dans [Démarrer](/fr/start).

## 1. Ajouter la dépendance

Avec Gradle :

```kotlin
dependencies {
    implementation("io.github.josias-mk:query-builder-jooq:0.2.0")
    implementation("io.github.josias-mk:query-builder-web:0.2.0")
}
```

Avec Maven :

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

`query-builder-jooq` te donne les colonnes, la condition et l'ordre pour jOOQ ; `query-builder-web` fait arriver `query` dans ton contrôleur, sans JPA. Le module jOOQ demande Java 21, comme jOOQ 3.21. Ton application a déjà `spring-boot-starter-webmvc` et `spring-boot-starter-jooq`.

## 2. Activer la bibliothèque

Ajoute `@EnableQuerySupport` sur la classe de ton application. C'est ce qui permet à ton contrôleur de recevoir l'URL déjà lue, à l'étape 4.

```java
package com.example.northwind;

import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableQuerySupport
public class NorthwindApplication {}
```

## 3. Écrire ce que l'URL a le droit de demander

Avec jOOQ, le dépôt est une classe que tu écris. Elle contient la déclaration, dans la méthode `declaration()` marquée `@Declaration("orders")`, et la requête jOOQ. Les chemins suivent les colonnes et les clés étrangères de la table : voir [Déclaration avec jOOQ](/fr/declare-jooq).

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

Le client peut maintenant écrire `filter[status]`, `filter[country]`, `sort=order_date` et `include=customer`. Tout autre nom est refusé.

Le type rendu par `declaration()`, `QueryDeclaration<Record, Query<Record>>`, dit deux choses : le type des lignes (`Record`) et le type de la requête lue (`Query<Record>`). Le second suit `Jooq.model(orders)` : c'est le type que ton contrôleur recevra à l'étape 4, et `findAll` s'en sert pour écrire la requête (`query.selects()`, `query.filters()`, `query.orders()`).

## 4. Recevoir l'URL lue dans le contrôleur

Le paramètre `@Declaration("orders")` choisit la déclaration du dépôt par son nom. Avec jOOQ, toutes les tables donnent le même type `Record` : c'est le nom qui les distingue.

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

### Hors d'un contrôleur

Le paramètre `query` n'existe que dans un contrôleur. Dans un traitement planifié, ou dans une route fonctionnelle de Spring (où `request.params()` donne les paramètres), tu lis l'URL toi-même : `read(…)` prend un dictionnaire, chaque nom avec sa liste de valeurs, et rend le `Query` de ton outil.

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

`read` refuse exactement comme pour un appel HTTP : `Map.of("filter[debtor]", List.of("1"))` serait refusé avec une erreur 400, car `debtor` n'est pas déclaré.

## 5. Choisir ce que l'API renvoie

`OrderResponse` lit la ligne que jOOQ rend. Une relation demandée par `include` est une colonne remplie avec `multiset`. La réponse regarde la ligne, pas l'URL : `row.field("customer")` rend `null` quand la colonne n'est pas dans la ligne.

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

## 6. Répondre quand l'URL est refusée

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

Quand l'URL demande quelque chose d'interdit, une `QueryException` est levée, avec le code HTTP et le paramètre refusé ; ce gestionnaire en fait une réponse. **400** : le nom n'est pas dans ta déclaration. **422** : le nom est permis, mais la valeur ne se lit pas.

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
