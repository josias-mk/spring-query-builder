# Ce que l'URL peut demander avec JPA

Cette page complète [Ce que l'URL peut demander](/fr/declare) avec ce qui est propre à Spring Data JPA : `urlQuery()` sur le dépôt, les déclarations nommées, et ce que JPA vérifie au démarrage.

## Sur le dépôt : `urlQuery()`

L'endroit le plus simple est une méthode `urlQuery()` sur le dépôt de l'entité :

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.Declaration;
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
    default UrlQueryDeclaration<Order> partnerQuery() {
        return UrlQuery.of(Jpa.model(Order.class))
                .sortables(
                        bind("order_date"))
                .build();
    }
}
```

Le contrôleur de [Démarrer](/fr/start-jpa) reçoit `ParsedQuery<Order> query`. La bibliothèque cherche alors la `urlQuery()` du dépôt des `Order`. `GET /orders?filter[status]=SHIPPED&sort=-order_date&size=3` rend les commandes 11, 10 et 8.

La seconde méthode, `partnerQuery()`, sert à la partie suivante.

## Une déclaration nommée

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.ParsedQuery;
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
    Page<OrderResponse> index(@Declaration("partner") ParsedQuery<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

`OrderService` est le service de [Démarrer](/fr/start-jpa) : il lit seulement `query`, donc il sert avec n'importe quelle déclaration.

`GET /partner/orders?sort=order_date&size=3` rend les commandes 1, 2 et 3. `GET /partner/orders?filter[status]=SHIPPED` est refusé, car la déclaration `partner` n'a pas de filtre :

```json
{"detail":"undeclared parameter: filter[status]; allowed: none","instance":"/partner/orders","status":400,"title":"Bad Request","parameter":"filter[status]"}
```

Sans `@Declaration`, le paramètre utilise la déclaration sans nom de l'entité : `urlQuery()` du dépôt.
## Où écrire une déclaration nommée

La méthode `@Declaration` peut être dans n'importe quel bean de l'application : le dépôt, le contrôleur, ou une classe `@Component` à toi. Elle ne prend aucun argument et rend un `UrlQueryDeclaration` de l'entité. Ici, la déclaration du personnel est écrite dans son contrôleur :

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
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
    UrlQueryDeclaration<Order> staffQuery() {
        return UrlQuery.of(Jpa.model(Order.class))
                .filterables(
                        bind("status"))
                .sortables(
                        bind("freight"))
                .build();
    }

    @GetMapping("/staff/orders")
    Page<OrderResponse> index(@Declaration("staff") ParsedQuery<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }
}
```

`GET /staff/orders?filter[status]=SHIPPED&sort=-freight&size=3` rend les commandes 5, 2 et 8. `sort=order_date` y est refusé.

Un nom vaut pour toute l'application et pour une entité. `@Declaration` sans nom est aussi possible : elle remplace alors `urlQuery()` du dépôt, et les deux ensemble sont refusés.

## Ce que JPA vérifie en plus

La bibliothèque vérifie aussi chaque chemin auprès de JPA, quand l'application a une seule `EntityManagerFactory`. Un champ présent dans la classe Java mais pas enregistré en base, comme un champ `@Transient`, est ainsi refusé. Pour un filtre `note` sur un tel champ, le message est `filter note: 'note' is not a mapped attribute of` suivi du nom de l'entité. Ce contrôle ne voit pas l'intérieur de ton propre code (`custom(…)`).

Une relation multiple ou une collection d'éléments se reconnaît à son annotation sur la classe : `@OneToMany`, `@ManyToMany` ou `@ElementCollection`. Un champ Java de type `List` sans l'une d'elles, comme une colonne JSON (`@JdbcTypeCode(SqlTypes.JSON)`), un tableau `String[]` ou une `List` convertie par `@Convert`, est une colonne multivaleur : une valeur comme une autre. Le tri et `fields` la prennent telle quelle, et c'est la base qui décide de l'ordre. Un filtre sur elle demande une conversion pour son type, comme tout autre filtre.

Ce même contrôle refuse deux autres cas :

- un champ que JPA range comme relation ou collection sans ces annotations sur la classe, par exemple déclaré dans `orm.xml`. Le message se termine par `is mapped without @OneToMany, @ManyToMany or @ElementCollection on the class: not supported` ;
- dans `fields`, un champ qui n'est pas une colonne, comme une relation ou un objet intégré : `field customer: 'customer' is not a column`.

Sans ce contrôle, par exemple avec plusieurs `EntityManagerFactory`, appelle `Jpa.validate(urlQuery, metamodel)` toi-même au démarrage avec le `Metamodel` de JPA. Sinon, ces deux cas ne sont pas refusés.

## Sans Spring MVC

Le contrôleur reçoit `query` grâce au module web. Ailleurs, par exemple dans un traitement planifié, tu lis les paramètres toi-même avec `read(…)` :

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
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
        ParsedQuery<Order> query = orders.urlQuery().read(Map.of(
                "filter[status]", List.of("SHIPPED"),
                "sort", List.of("order_date")));
        return orders.findAll(Translator.of(query).filters(), PageRequest.of(0, 20, Translator.of(query).sort())).map(Order::getId).toList();
    }
}
```

`read` prend les paramètres sous forme de dictionnaire : chaque nom avec sa liste de valeurs, comme dans l'URL. Il vérifie et refuse exactement comme pour un appel HTTP. Ici, ce sont les mêmes paramètres que l'URL `?filter[status]=SHIPPED&sort=order_date`. Sans Spring, rien ne vérifie la déclaration au démarrage : appelle toi-même `Jpa.validate(urlQuery(), entityManagerFactory.getMetamodel())`.
