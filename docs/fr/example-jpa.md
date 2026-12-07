# Un exemple complet avec JPA

L'application Northwind du dépôt (`examples/northwind`) vend des marchandises à des clients. Un client ouvre la première page, de deux commandes, des commandes des clients français dont les frais de port dépassent 20, les plus récentes d'abord, avec le client de chaque commande. Voici, dans l'ordre, les fichiers du dossier `order` que cette requête traverse. Les autres dossiers (`customer`, `employee`, `product`) suivent le même modèle.

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date&paginate=2
  │
  1. application.properties    Spring lit page et paginate
  2. NorthwindApplication      active la bibliothèque
  3. OrderController           reçoit l'argument `query` et le passe au service
  4. OrderService              `findAll(query.specification(), page)` lit la base : condition, ordre et relations demandées
  5. QueryExceptionHandler  une URL refusée devient une réponse 400 ou 422
  6. OrderRepository           declaration() dit ce que l'URL peut demander
```

`application.properties` : Spring lit `?paginate=2` (et `&page=2` pour la page suivante). Les autres lignes règlent la base de l'exemple.

```properties
spring.data.web.pageable.size-parameter=paginate
spring.data.web.pageable.one-indexed-parameters=true
spring.data.web.pageable.max-page-size=50

spring.jackson.default-property-inclusion=non_null
spring.jpa.open-in-view=false
spring.jpa.hibernate.ddl-auto=create
spring.jpa.defer-datasource-initialization=true

spring.sql.init.mode=always
spring.sql.init.data-locations=classpath:db/data.sql
```

`NorthwindApplication.java` : une annotation active `query-builder-web`, qui fournit le paramètre `query` aux contrôleurs (voir [Démarrer](/fr/start-jpa#_2-activer-la-bibliotheque)).

```java
package com.example.northwind;

import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableQuerySupport
public class NorthwindApplication {}
```

`OrderController.java` : l'argument `Query<Order> query` est le résultat de la lecture de l'URL de chaque requête HTTP ; son type suit l'outil de la déclaration (`Jpa.model`). La déclaration de ce que l'URL peut demander n'est pas ici : c'est la méthode `declaration()` du dépôt, `OrderRepository.java` ([Déclaration](/fr/declare) donne les autres endroits possibles).

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    @GetMapping("/orders/{id}")
    ResponseEntity<OrderResponse> show(@PathVariable int id, Query<Order> query) {
        return orders.find(id, query).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
```

`OrderService.java` : il prend la condition de `query`, lit la base, charge les relations multiples demandées et fabrique la réponse, dans une transaction en lecture seule.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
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

    Optional<OrderResponse> find(int id, Query<Order> query) {
        // your own condition: the id of the path, added to the filters of the URL
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(query.specification().and(thisOne)).map(OrderResponse::from);
    }
}
```

`PlaceFilter.java` : un filtre écrit en classe ([Écrire ton propre filtre](/fr/custom-filters)) : il convertit `France:Lyon` en `Place`, le vérifie, et rend une `Specification` de Spring Data. `filter[place]=France:Lyon` donne les commandes des clients d'une ville ; `filter[place]=Lyon` est un 422 avec le message de la classe.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.JpaFilterQuery;
import org.springframework.data.jpa.domain.Specification;

final class PlaceFilter implements JpaFilterQuery<Order, PlaceFilter.Place> {

    record Place(String country, String city) {}

    // 1. the text France:Lyon becomes a Place
    @Override
    public Place convert(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
        return new Place(parts[0], parts[1]);
    }

    // 2. the Place is checked: an error here is a 422
    @Override
    public void validate(Place place) {
        if (place.country().isBlank() || place.city().isBlank()) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
    }

    // 3. the Place becomes the condition: the orders of the customers of this country and city
    @Override
    public Specification<Order> condition(Place place) {
        return (order, query, cb) -> cb.and(
                cb.equal(order.get("customer").get("address").get("country"), place.country()),
                cb.equal(order.get("customer").get("address").get("city"), place.city()));
    }
}
```

`OrderResponse.java` et `CustomerResponse.java` : ce que l'API envoie. Une relation qui n'est pas chargée est absente (`Hibernate.isInitialized(…)` rend `false`) ; avec `include=customer`, `findAll` la charge et elle est là. `findAll(query.specification(), page)` charge aussi les relations multiples demandées (`details`).

```java
package com.example.northwind.order;

import com.example.northwind.customer.CustomerResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.Hibernate;

record OrderResponse(
        Integer id,
        LocalDate orderDate,
        LocalDate shippedDate,
        BigDecimal freight,
        OrderStatus status,
        CustomerResponse customer,
        List<Line> details) {

    static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderDate(),
                order.getShippedDate(),
                order.getFreight(),
                order.getStatus(),
                order.getCustomer() != null && Hibernate.isInitialized(order.getCustomer())
                        ? CustomerResponse.from(order.getCustomer())
                        : null,
                Hibernate.isInitialized(order.getDetails())
                        ? order.getDetails().stream().map(Line::from).toList()
                        : null);
    }

    record Line(BigDecimal unitPrice, Integer quantity, BigDecimal discount) {

        static Line from(OrderDetail detail) {
            return new Line(detail.getUnitPrice(), detail.getQuantity(), detail.getDiscount());
        }
    }
}
```

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.Hibernate;

public record CustomerResponse(
        String id,
        String companyName,
        String contactName,
        String country,
        String city,
        List<Placed> orders,
        List<Placed> shippedOrders) {

    public static CustomerResponse from(Customer customer) {
        Address address = customer.getAddress();
        return new CustomerResponse(
                customer.getId(),
                customer.getCompanyName(),
                customer.getContactName(),
                address.getCountry(),
                address.getCity(),
                Hibernate.isInitialized(customer.getOrders())
                        ? customer.getOrders().stream().map(Placed::from).toList()
                        : null,
                Hibernate.isInitialized(customer.getShippedOrders())
                        ? customer.getShippedOrders().stream().map(Placed::from).toList()
                        : null);
    }

    public record Placed(Integer id, LocalDate orderDate, BigDecimal freight) {

        static Placed from(Order order) {
            return new Placed(order.getId(), order.getOrderDate(), order.getFreight());
        }
    }
}
```

`FreightTotals.java` : une méthode à toi pour les sommes, décrite dans [Sommes et regroupements](/fr/totals). La requête HTTP de cette page ne l'utilise pas.

```java
package com.example.northwind.order;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

interface FreightTotals {

    Map<String, BigDecimal> freightByCustomer(Specification<Order> where);
}
```

`OrderRepository.java` : la méthode `declaration()` dit ce que l'URL peut demander, une seule fois ([Déclaration](/fr/declare)) ; elle est retrouvée grâce à l'entité du paramètre `query`.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;
import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;
import static io.github.josiasmk.querybuilder.jpa.Jpa.hibernateFilter;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order>, FreightTotals {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return QueryDeclaration.of(Jpa.model(Order.class))
                // what the client may write in filter[...]
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("shipped_date"),
                        // only equality and gt are allowed on the freight
                        bind("freight").operators(GREATER_THAN),
                        // through the customer of the order, and its address
                        bind("country", "customer.address.country"),
                        bind("city", "customer.address.city"),
                        // several customers are separated by ; so that a comma stays in a value
                        bind("customer", "customer.id").separator(";"),
                        // keeps an order if the text is in the company name of the customer or the last name of the employee
                        anyMatch("search", contains("customer.companyName"), contains("employee.lastName")),
                        // your own filters, with their own conversion
                        custom("place", new PlaceFilter()),
                        custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped)),
                        // the Hibernate filter of the entity
                        hibernateFilter("min_freight", "minFreight"))
                // what the client may write in sort
                .sortables(
                        bind("freight"),
                        bind("order_date"),
                        bind("company", "customer.companyName"))
                // what the client may write in fields
                .selectables(
                        bind("id"),
                        bind("order_date"),
                        bind("shipped_date"),
                        bind("freight"),
                        bind("status"))
                // what the client may write in include: relations, and computed values
                .includables(
                        bind("customer"),
                        bind("details"),
                        bind("details_product", "details.product"),
                        includable.count("details_count", "details"),
                        includable.sum("quantity_total", "details.quantity"))
                // the columns of the customer, for fields[customer]
                .selectables("customer",
                        bind("id"),
                        bind("company_name", "companyName"))
                // the sort when the URL has none
                .defaultSort("-order_date")
                .build();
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
        // the HTTP status of the exception: 400 or 422
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.status()), exception.getMessage());
        // the parameter of the URL that is refused
        problem.setProperty("parameter", exception.parameter());
        return problem;
    }
}
```

Les entités (`Order`, `OrderDetail`, `Customer`, …) sont des classes JPA ordinaires, montrées dans [Le modèle de l'exemple](/fr/model). Les données de test sont dans `db/data.sql`. Les clients ont un tri à eux et une relation multiple limitée aux commandes expédiées (`CustomerRepository`, `Customer`).

## Ce que l'API répond

| Requête HTTP | Réponse |
|---|---|
| `/orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date&paginate=2` | les commandes 12 et 8, les plus récentes d'abord, avec leur client ; 3 commandes en tout, la troisième (la 7) est sur `&page=2` |
| `/orders?include=details&sort=order_date` | chaque commande de la page avec ses lignes ; les lignes de toute la page arrivent par une seule requête SQL de plus |
| `/orders?filter[customer]=ALFKI;BONAP` | les deux clients (le séparateur de ce filtre est `;`) |
| `/orders?filter[country]=France` | les commandes des clients français (le filtre traverse le client) |
| `/orders?filter[freight][gt]=30` | les commandes dont les frais de port dépassent 30 |
| `/orders?filter[order_date][gte]=2026-06-01` | les commandes à partir de ce jour |
| `/orders?filter[order_date][between]=2026-02-01,2026-03-31` | les commandes 2, 3, 4 et 5 |
| `/orders?filter[shipped_date][null]=true` | les commandes sans date d'expédition |
| `/orders?filter[city][starts]=Ly` | les commandes des clients dont la ville commence par `Ly` |
| `/orders?filter[search]=ha` | `ha` dans le nom de la société ou dans le nom de famille de l'employé : les commandes 5, 6, 8, 10 et 11 |
| `/orders?filter[place]=France:Lyon` | les commandes 7, 8 et 9 (le filtre écrit en classe) |
| `/orders?filter[shipped]=1` | les commandes expédiées : `1` se lit `true`, et `false` donne les autres |
| `/orders?filter[min_freight]=20` | les commandes avec des frais de port d'au moins 20, par le filtre Hibernate de l'entité |
| `/orders?filter[debtor]=57` | 400, filtre inconnu |
| `/orders?filter[freight][lt]=5` | 400, comparaison non permise pour les frais de port |
| `/orders?include=media` | 400, relation absente de `declaration()` |
| `/orders?sort=created_at` | 400, tri absent de `declaration()` |
| `/orders?filter[order_date][gte]=hier` | 422 sur `filter.order_date` |
| `/orders?filter[status]=LOST` | 422 sur `filter.status` |
| `/orders?paginate=500` | 50 lignes au plus (`max-page-size`) |
| `/orders/2?include=customer` | la commande avec son client |
| `/orders/99` | 404 |
