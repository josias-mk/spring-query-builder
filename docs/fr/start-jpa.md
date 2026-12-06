# Démarrer avec JPA

Cette page complète [Démarrer](/fr/start) pour une application Spring Boot qui a déjà ses entités JPA. Elle va jusqu'à la première réponse et suit l'exemple Northwind du dépôt GitHub.

## 1. Ajouter la dépendance

::: warning
La version 0.1.0 n'est pas encore publiée sur Maven Central.
:::

Avec Gradle :

```kotlin
dependencies {
    implementation("io.github.mk-josias:query-builder-jpa:0.1.0")
    implementation("io.github.mk-josias:query-builder-web:0.1.0")
}
```

Avec Maven :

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

`query-builder-jpa` traduit l'URL pour Spring Data JPA ; `query-builder-web` donne la requête lue au contrôleur. Ton application a déjà `spring-boot-starter-webmvc` et `spring-boot-starter-data-jpa`.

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

Ajoute une méthode `urlQuery()` à ton dépôt. Elle contient trois parties : `filterables`, `sortables` et `includables`.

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

- `filterables` liste les filtres que le client peut écrire dans `filter[…]`.
  - `bind("status")` permet `filter[status]=SHIPPED`. La valeur est comparée au champ `status` de la commande.
  - `bind("country", "customer.address.country")` permet `filter[country]=France`. Le client écrit `country`, et la valeur est comparée au pays de l'adresse du client de la commande. Les points passent d'une entité à l'autre.
- `sortables` liste les tris que le client peut écrire dans `sort`. `bind("order_date")` permet `sort=order_date` (la plus ancienne en premier) et `sort=-order_date` (la plus récente en premier). Le nom `order_date` désigne le champ `orderDate` de la commande.
- `includables` liste les relations que le client peut faire charger avec `include`. `bind("customer")` permet `include=customer`.

Tout le reste est refusé. Par exemple, `filter[debtor]=57` donne une erreur 400, parce que `debtor` n'est pas dans `filterables`.

Tu n'as rien d'autre à brancher. Ton contrôleur, à l'étape suivante, demande des `Order`. La bibliothèque cherche alors le dépôt des `Order`, `OrderRepository`, et appelle sa méthode `urlQuery()`.

`JpaSpecificationExecutor<Order>` donne au dépôt la méthode `findAll(condition, page)` de Spring Data, dont l'étape 4 a besoin.

## 4. Recevoir l'URL lue, puis lire la base

Le contrôleur reçoit l'URL déjà lue et la passe à un service. Il ne parle ni à la base ni à Spring Data.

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

- `query` est l'URL de l'appel, déjà lue et comparée à la déclaration `urlQuery()`. Si l'URL demande quelque chose d'interdit, ta méthode `index` n'est pas appelée : la bibliothèque lève une exception avant (étape 6).
- `pageable` ne vient pas de la bibliothèque : Spring Data lit lui-même `page` et `size` dans l'URL.

Le service traduit l'URL pour Spring Data, lit la base et fabrique la réponse, dans une transaction en lecture seule :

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

- `Translator.of(query).filters()` est la condition, ici « le pays du client est France ». C'est une `Specification` de Spring Data.
- `Translator.of(query).sort()` est l'ordre, ici « date de commande, la plus récente en premier ». C'est un `Sort` de Spring Data.
- On garde le numéro de page et la taille de `pageable`, et on lui donne l'ordre de `query`, parce que c'est `query` qui a vérifié le paramètre `sort`.
- `orders.findAll(…)` est la méthode de Spring Data. Elle écrit la requête SQL avec la condition, l'ordre et la page, et l'exécute.

## 5. Choisir ce que l'API renvoie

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

`query.includes("customer")` dit si le client de l'API a demandé `include=customer`. Avec, la bibliothèque charge le client dans la même requête SQL que les commandes. Sans, la réponse met `null` à la place du nom, et le client n'est jamais lu.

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
        // the HTTP status of the exception: 400 or 422
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        // the parameter of the URL that is refused
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

Quand l'URL demande quelque chose d'interdit, la bibliothèque lève une `UrlQueryException`. Elle porte le code HTTP à renvoyer et le paramètre en faute. Ce gestionnaire en fait une réponse JSON au format standard `ProblemDetail` de Spring.

- **400** : le client demande un nom qui n'est pas dans ta déclaration.
- **422** : le nom est permis, mais la valeur ne se lit pas, par exemple une date mal écrite.

## Le résultat

Le client demande une page de deux commandes :

```
GET /orders?filter[country]=France&sort=-order_date&include=customer&size=2
```

L'API répond :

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

Les clients français ont 6 commandes. La page montre les deux plus récentes, chacune avec le nom de son client. Tout ce qui suit `content` est écrit par Spring Data, pas par la bibliothèque.

Les mêmes fichiers donnent aussi ces réponses :

| URL | Réponse |
|---|---|
| `/orders?filter[country]=France&sort=-order_date` | les mêmes commandes, avec `"customer": null` |
| `/orders?filter[country]=France&sort=-order_date&include=customer&size=2&page=1` | la page suivante : les commandes 8 et 7 |
| `/orders?filter[debtor]=57` | 400 |
| `/orders?sort=freight` | 400 |
| `/orders?include=details` | 400 |

La réponse 400 à `filter[debtor]=57` :

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: country, status","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

Le message donne au client la liste des filtres permis.

