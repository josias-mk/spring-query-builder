# Un exemple complet

L'application Northwind du dépôt (`examples/northwind`) vend des marchandises à des clients. Un client ouvre la deuxième page des commandes expédiées, les plus récentes d'abord, avec le client de chaque commande. Chaque fichier du dossier `order`, dans l'ordre où la requête les traverse. Les autres dossiers (`customer`, `employee`, `product`) suivent le même modèle.

```
GET /orders?filter[status]=SHIPPED&include=customer&sort=-order_date&paginate=3&page=2
  │
  1. application.properties    Spring lit page et paginate
  2. NorthwindApplication      enregistre l'argument de la bibliothèque
  3. OrderController           l'argument `query` porte where() et sort()
  4. UrlQueryExceptionHandler  une URL refusée devient une réponse 400 ou 422
  5. OrderRepository           urlQuery() déclare ce que l'URL peut demander ; findAll(where, pageRequest) de Spring Data
```

`application.properties` : Spring lit `?paginate=3&page=2`. Les autres lignes règlent la base de l'exemple.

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

`NorthwindApplication.java` : une annotation enregistre l'argument de `query-builder-web` (voir [Spring MVC](/fr/spring-mvc)).

```java
package com.example.northwind;

import io.github.mkjosias.querybuilder.web.EnableUrlQuerySupport;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableUrlQuerySupport
public class NorthwindApplication {}
```

`OrderController.java` : l'argument `JpaParsedQuery<Order> query` est la lecture de l'URL de chaque requête. La déclaration de ce que l'URL peut demander n'est pas ici : c'est la méthode `urlQuery()` du dépôt, plus bas ([Spring MVC](/fr/spring-mvc) liste les autres endroits possibles).

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    private final OrderRepository orders;

    OrderController(OrderRepository orders) {
        this.orders = orders;
    }

    @GetMapping("/orders")
    Page<OrderResponse> index(JpaParsedQuery<Order> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
        return orders.findAll(query.where(), pageRequest).map(OrderResponse::from);
    }

    @GetMapping("/orders/{id}")
    ResponseEntity<OrderResponse> show(@PathVariable int id, JpaParsedQuery<Order> query) {
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(query.where().and(thisOne))
                .map(OrderResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
```

`PlaceRule.java` : un filtre à toi, écrit avec une `Specification` de Spring Data. `filter[place]=France:Lyon` donne les commandes des clients d'une ville.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.jpa.JpaFilterRule;
import org.springframework.data.jpa.domain.Specification;

final class PlaceRule implements JpaFilterRule<Order> {

    @Override
    public Specification<Order> specification(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new InvalidFilterValueException("place", "expected country:city, for example France:Lyon");
        }
        return (order, query, cb) -> cb.and(
                cb.equal(order.get("customer").get("address").get("country"), parts[0]),
                cb.equal(order.get("customer").get("address").get("city"), parts[1]));
    }
}
```

`OrderResponse.java` et `CustomerResponse.java` : ce que l'API envoie. Une relation que personne n'a demandée n'est pas chargée, donc elle est absente (`Hibernate.isInitialized`) ; avec `include=customer`, elle est là.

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
                Hibernate.isInitialized(order.getCustomer()) && order.getCustomer() != null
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
        String id, String companyName, String contactName, String country, String city, List<Placed> orders) {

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
                        : null);
    }

    public record Placed(Integer id, LocalDate orderDate, BigDecimal freight) {

        static Placed from(Order order) {
            return new Placed(order.getId(), order.getOrderDate(), order.getFreight());
        }
    }
}
```

`OrderRepository.java` : la méthode `urlQuery()` déclare ce que l'URL peut demander, une seule fois ([Déclarer ce que l'URL peut demander](/fr/declare)) ; la bibliothèque la trouve par l'entité de l'argument.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.filter.FilterRules.anyMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.rule;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.spec;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.jpa.JpaValueRules;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default JpaUrlQuery<Order> urlQuery() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return JpaUrlQuery.of(Order.class)
                .filterable(
                        property("status"),
                        property("order_date"),
                        property("shipped_date"),
                        property("freight").operators(GREATER_THAN),
                        property("country", "customer.address.country"),
                        property("city", "customer.address.city"),
                        property("customer", "customer.id").separator(";"),
                        rule("search", anyMatch(contains("customer.companyName"), contains("employee.lastName"))),
                        rule("place", new PlaceRule()),
                        rule("shipped", spec(shipped)))
                .sortable(
                        property("freight"),
                        property("order_date"),
                        property("company", "customer.companyName"))
                .selectable(
                        property("id"),
                        property("order_date"),
                        property("shipped_date"),
                        property("freight"),
                        property("status"))
                .includable(
                        property("customer"),
                        property("details"),
                        property("details_product", "details.product"),
                        rule("details_count", JpaValueRules.count("details")),
                        rule("quantity_total", JpaValueRules.sum("details.quantity")))
                .selectable("customer",
                        property("id"),
                        property("company_name", "companyName"))
                .defaultSort("-order_date")
                .build();
    }
}
```

`UrlQueryExceptionHandler.java` : les deux exceptions de la bibliothèque étendent `UrlQueryException`, qui porte le statut et le paramètre en faute.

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

Les entités (`Order`, `OrderDetail`, `Customer`, …) sont des classes JPA ordinaires : voir `examples/northwind/src/main/java/com/example/northwind`. Les données de test sont dans `db/data.sql`. Les clients déclarent un tri et une relation à eux (`CustomerController`).

## Ce que l'API répond

| Requête | Réponse |
|---|---|
| `/orders?filter[status]=SHIPPED&include=customer&sort=-order_date&paginate=3&page=2` | les commandes 7, 5 et 3, les plus récentes d'abord, avec leur client ; 8 commandes expédiées en tout |
| `/orders?include=details&sort=order_date` | chaque commande de la page avec ses lignes, chargées par la même requête |
| `/orders?filter[customer]=ALFKI;BONAP` | les deux clients (le séparateur de ce filtre est `;`) |
| `/orders?filter[country]=France` | les commandes des clients français (le filtre traverse le client) |
| `/orders?filter[freight][gt]=30` | les commandes dont le port dépasse 30 |
| `/orders?filter[order_date][gte]=2026-06-01` | les commandes à partir de ce jour |
| `/orders?filter[order_date][between]=2026-02-01,2026-03-31` | les commandes 2, 3, 4 et 5 |
| `/orders?filter[shipped_date][null]=true` | les commandes sans date d'expédition |
| `/orders?filter[city][starts]=Ly` | les commandes des clients dont la ville commence par `Ly` |
| `/orders?filter[search]=ha` | `ha` dans le nom de la société ou dans le nom de famille de l'employé : les commandes 5, 6, 8, 10 et 11 |
| `/orders?filter[place]=France:Lyon` | les commandes 7, 8 et 9 (la règle à soi) |
| `/orders?filter[shipped]=1` | les commandes expédiées (la `Specification`) |
| `/orders?filter[debtor]=57` | 400, filtre inconnu |
| `/orders?filter[freight][lt]=5` | 400, comparaison non déclarée pour le port |
| `/orders?include=media` | 400, relation non déclarée |
| `/orders?sort=created_at` | 400, tri non déclaré |
| `/orders?filter[order_date][gte]=hier` | 422 sur `filter.order_date` |
| `/orders?filter[status]=LOST` | 422 sur `filter.status` |
| `/orders?paginate=500` | 50 lignes au plus (`max-page-size`) |
| `/orders/2?include=customer` | la commande avec son client |
| `/orders/99` | 404 |
