# Spring MVC

Le module `query-builder-web` donne au contrôleur la lecture de l'URL comme argument : pas de `@RequestParam` en dictionnaire, pas d'appel à `read(params)`.

```
GET /staff/orders?filter[status]=SHIPPED&sort=-freight
  │
  ▼ argument @UrlQuery("staff") JpaParsedQuery<Order> query
  │   trouve la déclaration « staff » : une méthode du contrôleur, le dépôt de l'entité, ou un bean
  │   lit les paramètres de la requête courante, les vérifie
  ▼
query.where() · query.sort()
```

## Enregistrer l'argument

Une annotation sur une classe de configuration ou sur la classe de l'application :

```java
@EnableUrlQuerySupport
```

`@Import(UrlQueryWebConfiguration.class)` fait la même chose : l'annotation ne fait qu'importer cette classe.

Sans Spring MVC, le cœur et le module JPA fonctionnent toujours : `urlQuery.read(params)` lit un dictionnaire de paramètres.

## Où vit la déclaration

Trois endroits, tous égaux ; aucun n'est obligatoire. La bibliothèque cherche dans cet ordre et garde le premier trouvé :

1. **Une méthode du contrôleur**, annotée `@UrlQueryDeclaration`, qui reçoit le constructeur de l'entité (plus bas).
2. **Le dépôt de l'entité** : une méthode `urlQuery()` sans argument qui rend un `JpaUrlQuery<Order>`.
3. **Un bean** `JpaUrlQuery<Order>` (plus bas).

La déclaration se construit une fois ; elle est gardée et partagée par toutes les requêtes. Un paramètre `JpaParsedQuery<Order>` sans annotation utilise la méthode sans nom, `urlQuery()`, ou l'unique bean de cette entité. L'exemple Northwind déclare sur les dépôts ([Un exemple complet](/fr/example)) ; voir [Déclarer ce que l'URL peut demander](/fr/declare) pour ce que dit une déclaration.

### Sur le dépôt

```java
package com.example.northwind.product;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    default JpaUrlQuery<Product> urlQuery() {
        return JpaUrlQuery.of(Product.class)
                .filterable(
                        bind("category", "category.name"),
                        bind("discontinued"),
                        bind("tag", "tags"),
                        bind("rating_over", "rating").compare(GREATER_THAN))
                .sortable(
                        bind("name"),
                        bind("unit_price"))
                .includable(bind("category"))
                .defaultSort("name")
                .build();
    }
}
```

`@UrlQuery("staff")` sur un paramètre cherche la méthode `staff()` du dépôt au lieu de `urlQuery()`.

## Dans le contrôleur

Une méthode annotée `@UrlQueryDeclaration` reçoit un constructeur de l'entité et déclare ce que l'URL peut demander. Elle est appelée une fois. Un paramètre `JpaParsedQuery<Order>` sans annotation utilise la méthode sans nom.

## Plusieurs déclarations pour une entité

Une entité peut avoir une déclaration différente à chaque point d'entrée. Un nom relie la méthode au paramètre :

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.web.UrlQuery;
import io.github.mkjosias.querybuilder.web.UrlQueryDeclaration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderReportController {

    @UrlQueryDeclaration("staff")
    void staff(JpaUrlQuery.Builder<Order> urlQuery) {
        urlQuery.filterable(bind("status")).sortable(bind("freight"));
    }

    @UrlQueryDeclaration("partner")
    void partner(JpaUrlQuery.Builder<Order> urlQuery) {
        urlQuery.sortable(bind("order_date"));
    }

    @GetMapping("/staff/orders")
    String staffOrders(@UrlQuery("staff") JpaParsedQuery<Order> query) {
        return query.sort().toString();
    }

    @GetMapping("/partner/orders")
    String partnerOrders(@UrlQuery("partner") JpaParsedQuery<Order> query) {
        return query.sort().toString();
    }
}
```

`/staff/orders?filter[status]=SHIPPED&sort=freight` est lue. `/partner/orders?filter[status]=SHIPPED` donne un 400 sur `filter[status]` : cette déclaration ne l'autorise pas.

## Une déclaration dans un bean

Quand aucune méthode du contrôleur ne porte le nom, un bean de ce nom est utilisé : `@UrlQuery("archive")` trouve le bean `archive`. Un paramètre sans annotation utilise l'unique bean `JpaUrlQuery<Order>`.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OrderDeclarations {

    @Bean
    JpaUrlQuery<Order> archive() {
        return JpaUrlQuery.of(Order.class).filterable(bind("status")).build();
    }
}
```

## Quand rien n'est trouvé

Si aucune méthode du contrôleur, aucune méthode du dépôt et aucun bean ne porte le nom, la première requête échoue avec une `IllegalStateException` qui nomme la déclaration et l'entité. Une URL que la déclaration refuse lève la `UrlQueryException` de la bibliothèque : transforme-la en réponse 400 ou 422 comme le montre [Valider ce que le client envoie](/fr/validate).
