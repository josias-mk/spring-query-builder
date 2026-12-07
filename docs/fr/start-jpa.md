# Démarrer avec JPA

Pour une application Spring Boot qui a déjà ses entités JPA, les étapes vont de l'ajout de la dépendance à la première réponse de l'API, avec l'exemple Northwind du dépôt GitHub `josias-mk/spring-query-builder`. Les étapes communes à JPA et à jOOQ sont dans [Démarrer](/fr/start).

## 1. Ajouter la dépendance

Avec Gradle :

```kotlin
dependencies {
    implementation("io.github.josias-mk:query-builder-jpa:0.2.0")
    implementation("io.github.josias-mk:query-builder-web:0.2.0")
}
```

Avec Maven :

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

`query-builder-jpa` te donne la condition et l'ordre pour Spring Data JPA ; `query-builder-web` fait arriver `query` dans ton contrôleur. Ton application a déjà `spring-boot-starter-webmvc` et `spring-boot-starter-data-jpa`.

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

Ajoute une méthode `declaration()` à ton dépôt. Elle contient trois parties : `filterables`, `sortables` et `includables`.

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

- `filterables` liste les filtres que le client peut écrire dans `filter[…]`.
  - `bind("status")` permet `filter[status]=SHIPPED`. La valeur est comparée au champ `status` de la commande.
  - `bind("country", "customer.address.country")` permet `filter[country]=France`. Le client écrit `country`, et la valeur est comparée au pays de l'adresse du client de la commande. Les points passent d'une entité à l'autre.
- `sortables` liste les tris que le client peut écrire dans `sort`. `bind("order_date")` permet `sort=order_date` (la plus ancienne en premier) et `sort=-order_date` (la plus récente en premier). Le nom `order_date` désigne le champ `orderDate` de la commande.
- `includables` liste les relations que le client peut faire charger avec `include`. `bind("customer")` permet `include=customer`.

Tout le reste est refusé. Par exemple, `filter[debtor]=57` donne une erreur 400, parce que `debtor` n'est pas dans `filterables`.

Le type rendu par la méthode, `QueryDeclaration<Order, Query<Order>>`, dit deux choses : l'entité (`Order`) et le type de la requête lue (`Query<Order>`). Le second suit `Jpa.model(Order.class)` : c'est le type que ton contrôleur recevra à l'étape 4.

Tu n'as rien d'autre à brancher. Ton contrôleur, à l'étape suivante, demande des `Order`. L'URL est alors lue avec la méthode `declaration()` du dépôt des `Order`, `OrderRepository`.

Le dépôt `OrderRepository` étend `JpaSpecificationExecutor<Order>`, une interface de Spring Data. Elle ajoute les méthodes `findAll(specification, page)`, qui rend une page de commandes, et `findOne(specification)`, qui rend un `Optional<Order>` : la commande trouvée, ou rien. La bibliothèque n'impose aucune autre interface au dépôt.

## 4. Recevoir l'URL lue, puis lire la base

Le contrôleur reçoit l'URL déjà lue et la passe à un service. Il ne parle ni à la base ni à Spring Data.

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

- `query` est l'URL de l'appel, déjà lue et comparée à la déclaration `declaration()`. Son type, `Query<Order>`, suit la déclaration : elle est écrite avec `Jpa.model(Order.class)`, donc la requête lue donne les pièces de Spring Data JPA. Si tu écris ici le `Query` du module jOOQ, l'application ne démarre pas. Si l'URL demande quelque chose d'interdit, ta méthode `index` n'est pas appelée : une exception est levée avant (étape 6).
- `pageable` ne vient pas de la bibliothèque : Spring Data lit lui-même `page` et `size` dans l'URL.

Le service prend la condition de `query`, lit la base et fabrique la réponse, dans une transaction en lecture seule :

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

- Le service appelle `orders.findAll(query.specification(), page)`. `orders` est le dépôt des commandes. `query.specification()` est la `Specification` de Spring Data. Elle ajoute à la requête SQL de `findAll` ce que la bibliothèque a lu dans l'URL : la condition (`filter[country]=France` : les commandes dont le client est en France), le `ORDER BY` du tri (`sort=-order_date` : la commande la plus récente en premier) et le `JOIN` du client demandé (`include=customer`). `findAll` rend la page de commandes qui correspond.
- Spring Data remplit aussi `pageable` avec le paramètre `sort` de l'URL, sans le contrôler. Pour `GET /orders?sort=-order_date`, `pageable` demande un tri sur un champ nommé `-order_date`, qui n'existe pas dans `Order` : `findAll` échoue. `PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())` crée une page avec seulement le numéro et la taille. Le tri vient de `query.specification()`, que la bibliothèque a lu et contrôlé avec la déclaration.
- `orders.findAll(…)` est la méthode de Spring Data. Elle écrit la requête SQL avec la condition, l'ordre et la page, et l'exécute.

### Hors d'un contrôleur

Le paramètre `query` n'existe que dans un contrôleur. Dans un traitement planifié, ou dans une route fonctionnelle de Spring (où `request.params()` donne les paramètres), tu lis l'URL toi-même : `read(…)` prend un dictionnaire, chaque nom avec sa liste de valeurs, et rend le `Query` de ton outil.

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

`read` refuse exactement comme pour un appel HTTP : `Map.of("filter[debtor]", List.of("1"))` serait refusé avec une erreur 400, car `debtor` n'est pas déclaré. Hors du module web, rien ne vérifie la déclaration au démarrage : appelle toi-même `Jpa.validate(orders.declaration(), entityManagerFactory.getMetamodel())`.

## 5. Choisir ce que l'API renvoie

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

La réponse ne regarde pas l'URL : elle regarde ce que l'entité contient. `Hibernate.isInitialized(order.getCustomer())` dit si le client est chargé. Avec `include=customer`, `findAll` le charge dans la même requête SQL que les commandes. Sans `include`, l'entité ne garde qu'une référence vide : lire le nom ferait une requête de plus, ou échouerait si la transaction est finie. La réponse met alors `null` à la place du nom. `order.getCustomer() != null` couvre une commande sans client.

Avec `include=customer`, la requête de la page joint le client : une commande a un seul client, donc chaque commande arrive avec son client, en une seule requête SQL. Une relation multiple relie une commande à plusieurs éléments : `details` sont les lignes d'une commande. Les `details` ne sont pas joints : ils sont chargés dans une requête de plus, juste après la page. Voir [Relations](/fr/relations-jpa).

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
        // the HTTP status of the exception: 400 or 422
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        // the parameter of the URL that is refused
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

Quand l'URL demande quelque chose d'interdit, une `QueryException` est levée. Elle porte le code HTTP à renvoyer et le paramètre refusé. Ce gestionnaire en fait une réponse JSON au format standard `ProblemDetail` de Spring.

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

