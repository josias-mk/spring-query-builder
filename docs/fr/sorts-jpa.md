# Tris avec JPA

Ce que le client écrit dans `sort` est expliqué dans [Tris](/fr/sorts).

## Le code de cette page

Toute la page utilise ce dépôt, sauf la dernière partie. Le contrôleur et `OrderResponse` sont ceux de [Démarrer](/fr/start-jpa).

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
                // allows sort=id, sort=order_date, sort=freight, and sort=company (the company name of the customer)
                .sortables(
                        bind("id"),
                        bind("order_date"),
                        bind("freight"),
                        bind("company", "customer.companyName"))
                // the sort when the URL has none: the newest first
                .defaultSort("-order_date")
                .build();
    }
}
```

## Le tri et la clé primaire

Si ta requête JPA à toi regroupe les lignes (`group by`) et utilise `query.orders(root, cb)`, ce tri contient aussi la clé primaire, qui n'a pas sa place dans un `group by`. Dans ce cas, écris ton propre ordre.

## Un tri à toi : `custom`

Quand l'ordre ne vient pas d'un seul champ, tu l'écris toi-même avec `custom(nom, …)`. Cet exemple trie les clients par la longueur du nom de leur société. Le contrôleur des clients suit le même modèle que celui des commandes.

```java
package com.example.northwind.customer;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default QueryDeclaration<Customer, Query<Customer>> declaration() {
        return QueryDeclaration.of(Jpa.model(Customer.class))
                .sortables(
                        bind("company_name"),
                        // your own sort: sort=name_length, or sort=-name_length when ascending is false
                        custom("name_length", (root, cb, ascending) -> ascending
                                ? cb.asc(cb.length(root.get("companyName")))
                                : cb.desc(cb.length(root.get("companyName")))))
                .build();
    }
}
```

La fonction reçoit trois choses : `root`, la ligne de la requête JPA ; `cb`, le `CriteriaBuilder` de JPA, qui fabrique les expressions ; et `ascending`, qui vaut `true` pour `sort=name_length` et `false` pour `sort=-name_length`. Elle rend l'ordre JPA à appliquer.

`GET /customers?sort=name_length` rend `BONAP` (« Bon app' », 8 caractères), `ERNSH`, `HANAR`, `FRUIT`, puis `ALFKI` (« Alfreds Futterkiste », 19 caractères). `sort=-name_length` rend l'ordre inverse.

Un tri à toi prend sa place dans l'URL comme les autres : `sort=name_length,company_name` trie d'abord par longueur, puis par nom.

Un tri à toi est dans la même `Specification` que les autres tris : `query.specification()` applique tout l'ordre demandé, tris à toi compris. Le service de [Démarrer](/fr/start-jpa) n'a rien à changer.
