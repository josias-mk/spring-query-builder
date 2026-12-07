# Filtre à toi avec JPA

L'idée d'un filtre à toi est expliquée dans [Écrire ton propre filtre](/fr/custom-filters).

## Le code de cette page

Les exemples utilisent ce dépôt. Le contrôleur et `OrderResponse` sont ceux de [Démarrer avec JPA](/fr/start-jpa).

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.condition.Conditions.field;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        // the text of filter[ordered_from] becomes a LocalDate, then your lambda gives the condition
                        custom("ordered_from", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date)),
                        // the text true or false becomes a Boolean
                        custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped)),
                        // your own conversion: the text is an Instant, turned into a date in Paris
                        custom("ordered_from_instant", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
                                .convert(raw -> Instant.parse(raw).atZone(ZoneId.of("Europe/Paris")).toLocalDate()),
                        // your own check: a date in the future is refused with a 422 error
                        custom("ordered_from_past", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
                                .validate(date -> !date.isAfter(LocalDate.now()), "the date is in the future"),
                        // a filter written as a class: PlaceFilter, below
                        custom("place", new PlaceFilter()),
                        // you receive the raw text and the conversion yourself; here the text is not read
                        QueryDeclaration.custom("not_shipped", (raw, conversion) -> field(Order::getShippedDate).isEmpty()))
                .sortables(
                        QueryDeclaration.bind("order_date"))
                .build();
    }
}
```


## Un filtre en classe : `JpaFilterQuery`

Quand le filtre a plusieurs étapes, une classe les range mieux. Tu implémentes `JpaFilterQuery<Entité, Valeur>`. Seule `condition` est obligatoire. `convert` et `validate` sont facultatives : sans `convert`, le texte est converti dans le type de la valeur.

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

Dans le dépôt, `custom("place", new PlaceFilter())` branche la classe :

- `filter[place]=France:Lyon` rend les commandes 7, 8 et 9.
- `filter[place]=Lyon` n'a pas de deux-points : `convert` lève une `IllegalArgumentException`, et le client reçoit une erreur 422 avec son message, `expected country:city, for example France:Lyon`.
- `filter[place]=France:` a une ville vide : c'est `validate` qui refuse, avec le même message.

Une `IllegalArgumentException` levée dans `convert` ou `validate` donne une erreur 422 avec son message. Une autre exception levée par la conversion donne une erreur 422 avec `unreadable value: …`.

## Une condition sans JPA : `QueryDeclaration.custom`

Tu peux aussi écrire la condition avec les mots de Spring Query Builder (`field(…)`, `and`, `or`), qui ne dépendent ni de JPA ni de jOOQ. Le module de ton outil la convertit ensuite en `Specification`.

Le filtre `not_shipped` du dépôt garde les commandes sans date d'expédition : `filter[not_shipped]=yes` rend les commandes 4, 6, 9 et 12. Il ne lit pas la valeur : n'importe quelle valeur non vide l'allume.

`QueryDeclaration.custom(nom, (raw, conversion) -> condition)` reçoit le texte de l'URL (`raw`) et l'outil de conversion (`conversion`), pour lire la valeur si tu en as besoin. `field(Order::getShippedDate)` désigne un champ de l'entité par son getter.

Les mots possibles sont ceux des comparaisons de l'URL :

- `is`, `isNot`, `in` : `field(Order::getStatus).is(OrderStatus.SHIPPED)` ;
- `greaterThan`, `lessThan`, `atLeast`, `atMost`, `between` : `field(Order::getOrderDate).atLeast(day)` ;
- `contains`, `startsWith`, `endsWith` : `field(Customer::getCompanyName).startsWith("Ha")` ;
- `isEmpty`, `isNotEmpty` : `field(Order::getShippedDate).isEmpty()` ;
- `and`, `or`, pour les combiner : `field(Order::getShippedDate).isEmpty().or(field(Order::getFreight).greaterThan(new BigDecimal("60")))`.

Ce que ces mots ne disent pas s'écrit avec `custom(…)` et une `Specification`, comme dans [Le code de cette page](#le-code-de-cette-page).

## Un filtre Hibernate déjà écrit sur l'entité

Si ton entité porte un `@Filter` d'Hibernate, l'URL peut l'allumer sans que tu écrives de condition : voir [Allumer un filtre Hibernate](/fr/hibernate-filter).

