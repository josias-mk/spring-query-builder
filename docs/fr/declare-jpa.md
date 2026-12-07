# Déclaration avec JPA

Ce qui ne dépend pas de l'outil est dans [Déclaration](/fr/declare).

## Sur le dépôt : `declaration()`

L'endroit le plus simple est une méthode `declaration()` sur le dépôt de l'entité :

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.QueryDeclaration;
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
                // allows sort=order_date
                .sortables(
                        bind("order_date"))
                // allows include=customer
                .includables(
                        bind("customer"))
                .build();
    }

    // a second declaration, named partner: it allows less, and is used by /partner/orders
    @Declaration("partner")
    default QueryDeclaration<Order, Query<Order>> partnerQuery() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .sortables(
                        bind("order_date"))
                .build();
    }
}
```

Le contrôleur de [Démarrer](/fr/start-jpa) reçoit `Query<Order> query` : l'URL est lue avec la méthode `declaration()` du dépôt des `Order`. `GET /orders?filter[status]=SHIPPED&sort=-order_date&size=3` rend les commandes 11, 10 et 8.

La seconde méthode, `partnerQuery()`, est la déclaration nommée de la section suivante.

## Une déclaration nommée

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PartnerOrderController {

    private final OrderService orders;

    PartnerOrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/partner/orders")
    // @Declaration("partner") picks the declaration named partner
    Page<OrderResponse> index(@Declaration("partner") Query<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

Le contrôleur utilise le service `OrderService` et la réponse `OrderResponse` de [Démarrer](/fr/start-jpa). Le service lit seulement `query`, donc il sert avec n'importe quelle déclaration :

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

La réponse met le nom du client seulement quand il est chargé, c'est-à-dire avec `include=customer` :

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

`GET /partner/orders?sort=order_date&size=3` rend les commandes 1, 2 et 3. `GET /partner/orders?filter[status]=SHIPPED` est refusé, car la déclaration `partner` n'a pas de filtre :

```json
{"detail":"undeclared parameter: filter[status]; allowed: none","instance":"/partner/orders","status":400,"title":"Bad Request","parameter":"filter[status]"}
```

Sans `@Declaration`, le paramètre utilise la déclaration sans nom de l'entité : `declaration()` du dépôt.

## Où écrire une déclaration nommée

La méthode `@Declaration` peut être dans n'importe quel bean de l'application : le dépôt, le contrôleur, ou une classe `@Component` à toi. Elle ne prend aucun argument et rend un `QueryDeclaration` de l'entité. Ici, la déclaration du personnel est écrite dans son contrôleur :

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StaffOrderController {

    private final OrderService orders;

    StaffOrderController(OrderService orders) {
        this.orders = orders;
    }

    // the declaration named staff is written in the controller itself
    @Declaration("staff")
    QueryDeclaration<Order, Query<Order>> staffQuery() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        bind("status"))
                .sortables(
                        bind("freight"))
                .build();
    }

    @GetMapping("/staff/orders")
    Page<OrderResponse> index(@Declaration("staff") Query<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

`GET /staff/orders?filter[status]=SHIPPED&sort=-freight&size=3` rend les commandes 5, 2 et 8. `sort=order_date` y est refusé.

Un nom est unique pour une entité, dans toute l'application. `@Declaration` sans nom est aussi possible : elle remplace alors `declaration()` du dépôt, et les deux ensemble sont refusés.

## Ce que JPA vérifie en plus

Au démarrage, chaque chemin est aussi vérifié auprès de JPA, quand l'application a une seule `EntityManagerFactory`. Un champ présent dans la classe Java mais pas enregistré en base, comme un champ `@Transient`, est ainsi refusé. Pour un filtre `note` sur un tel champ, le message est `filter note: 'note' is not a mapped attribute of` suivi du nom de l'entité. Ce contrôle ne voit pas l'intérieur de ton propre code (`custom(…)`).

Une relation multiple ou une collection d'éléments se reconnaît à son annotation sur la classe : `@OneToMany`, `@ManyToMany` ou `@ElementCollection`. Un champ Java de type `List` sans l'une d'elles, comme une colonne JSON (`@JdbcTypeCode(SqlTypes.JSON)`), un tableau `String[]` ou une `List` convertie par `@Convert`, est une colonne multivaleur : une valeur comme une autre. Le tri et `fields` la prennent telle quelle, et c'est la base qui décide de l'ordre. Un filtre sur elle demande une conversion pour son type, comme tout autre filtre.

Ce même contrôle refuse deux autres cas :

- un champ que JPA range comme relation ou collection sans ces annotations sur la classe, par exemple déclaré dans `orm.xml`. Le message se termine par `is mapped without @OneToMany, @ManyToMany or @ElementCollection on the class: not supported` ;
- dans `fields`, un champ qui n'est pas une colonne, comme une relation ou un objet intégré : `field customer: 'customer' is not a column`.

Sans ce contrôle, par exemple avec plusieurs `EntityManagerFactory`, appelle `Jpa.validate(declaration, metamodel)` toi-même au démarrage avec le `Metamodel` de JPA. Sinon, ces deux cas ne sont pas refusés.
