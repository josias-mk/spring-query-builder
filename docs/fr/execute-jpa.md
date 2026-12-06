# Exécuter avec JPA : `filters()` et `sort()`

Cette page complète [Exécuter la requête](/fr/execute) avec ce qui est propre à Spring Data JPA : les appels les plus courants de ton dépôt.

## Le code de cette page

Le dépôt est celui de [Démarrer](/fr/start-jpa). Le contrôleur a quatre routes, une par appel, et passe l'URL lue à un service :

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
                // allows sort=order_date
                .sortables(
                        bind("order_date"))
                // allows include=customer
                .includables(
                        bind("customer"))
                .build();
    }
}
```

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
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
    Page<OrderResponse> index(ParsedQuery<Order> query, Pageable pageable) {
        return orders.search(query, pageable);
    }

    @GetMapping("/orders/{id}")
    ResponseEntity<OrderResponse> show(@PathVariable int id, ParsedQuery<Order> query) {
        return orders.find(id, query).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/orders/count")
    long count(ParsedQuery<Order> query) {
        return orders.count(query);
    }

    @GetMapping("/orders/open")
    Page<OrderResponse> open(ParsedQuery<Order> query, Pageable pageable) {
        return orders.searchOpen(query, pageable);
    }
}
```

Le service fait le travail de chaque route :

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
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

    Page<OrderResponse> search(ParsedQuery<Order> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        return orders.findAll(Translator.of(query).filters(), pageRequest).map(order -> OrderResponse.from(order, query));
    }

    Optional<OrderResponse> find(int id, ParsedQuery<Order> query) {
        // your own condition: the id of the path, added to the filters of the URL
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(Translator.of(query).filters().and(thisOne)).map(order -> OrderResponse.from(order, query));
    }

    long count(ParsedQuery<Order> query) {
        // the number of orders that pass the filters of the URL
        return orders.findBy(Translator.of(query).filters(), q -> q.count());
    }

    Page<OrderResponse> searchOpen(ParsedQuery<Order> query, Pageable pageable) {
        // your own condition, added to the filters of the URL: the client cannot remove it
        Specification<Order> notCancelled = (order, criteria, cb) -> cb.notEqual(order.get("status"), OrderStatus.CANCELLED);
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        return orders.findAll(Translator.of(query).filters().and(notCancelled), pageRequest).map(order -> OrderResponse.from(order, query));
    }
}
```

`OrderResponse` est celui de [Démarrer](/fr/start-jpa).

## Une page : `findAll`

`findAll(Translator.of(query).filters(), pageRequest)` rend une page de commandes. C'est la route `/orders`, expliquée pas à pas dans [Démarrer](/fr/start-jpa#_4-recevoir-l-url-lue-puis-lire-la-base).

La page et sa taille ne sont pas lues par la bibliothèque. Spring Data les lit lui-même dans l'URL, dans le `Pageable`. Par défaut, ses paramètres s'appellent `page` (à partir de 0) et `size`. `GET /orders?filter[country]=France&sort=-order_date&page=1&size=4` rend la deuxième page de quatre commandes françaises : 4 et 3, les deux plus anciennes des six.

Tu changes ces noms dans `application.properties`, avec les réglages de Spring Data : `spring.data.web.pageable.page-parameter`, `size-parameter`, `one-indexed-parameters` (pages comptées à partir de 1) et `max-page-size`. L'exemple Northwind les règle ainsi : `?paginate=2` pour la taille, et des pages qui commencent à 1.

Chaque ligne est sur une seule page, même quand le tri donne deux lignes à égalité : voir [Deux lignes à égalité](/fr/sorts#deux-lignes-a-egalite).

## Une seule ligne : `findOne`

`/orders/{id}` rend une commande. La condition de l'URL est complétée par « l'identifiant vaut `id` », avec `and` :

- `GET /orders/2?include=customer` rend la commande 2 avec son client : `{"id":2,"orderDate":"2026-02-05","status":"SHIPPED","customer":"Alfreds Futterkiste"}`.
- `GET /orders/2` rend la même commande, avec `"customer":null`.
- `GET /orders/2?filter[status]=NEW` répond 404 : la commande 2 existe, mais elle est expédiée, donc elle ne respecte pas le filtre.
- `GET /orders/99` répond 404.

## Un compte : `findBy`

`findBy(Translator.of(query).filters(), q -> q.count())` compte les lignes sans les lire. `GET /orders/count?filter[country]=France` répond `6`.

`include` n'a pas d'effet sur un compte : rien n'est chargé. `GET /orders/count?filter[country]=France&include=customer` répond aussi `6`.

`findBy` sait aussi rendre la première ligne (`q -> q.first()`) ou une page d'une autre classe que l'entité (`q -> q.as(…).page(pageRequest)`) : voir la documentation de Spring Data sur `findBy`.

## Ajouter une condition à toi : `and`

Une route peut imposer sa propre condition, en plus de celle du client. `/orders/open` n'affiche jamais les commandes annulées : `Translator.of(query).filters().and(notCancelled)`.

- `GET /orders?filter[country]=Austria` rend les commandes 5 et 6.
- `GET /orders/open?filter[country]=Austria` rend seulement la commande 5 : la 6 est annulée.

Le client ne peut pas retirer ta condition : elle ne vient pas de l'URL.

## Quand `include` charge, et quand il ne charge pas

`include=customer` charge le client dans la même requête SQL quand tu lis des entités : `findAll`, `findOne`, et une page d'entités. Une relation multiple (`include=details`) se charge quand ta réponse la lit, en une requête pour toute la page : voir [Une relation multiple](/fr/relations#une-relation-multiple). Il ne charge rien quand aucune entité n'est lue, comme pour un compte, ni quand ta requête rend des colonnes au lieu d'entités (voir [Colonnes](/fr/columns-jpa)).

## Voir aussi

- Lire seulement certaines colonnes : [Colonnes](/fr/columns-jpa).
- Une somme ou un regroupement : [Sommes et regroupements](/fr/totals).
- Allumer un filtre Hibernate de l'entité : [Allumer un filtre Hibernate](/fr/hibernate-filter).

