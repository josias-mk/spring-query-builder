# Relations avec JPA

Cette page complète [Relations](/fr/relations) avec ce qui est propre à Spring Data JPA : le code, le chargement des relations, et les relations limitées par `@SQLRestriction`.

## Le code de cette page

Les exemples utilisent ce dépôt, sauf la dernière partie. Le contrôleur est celui de [Démarrer avec JPA](/fr/start-jpa).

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
                // a dot goes through a relation: the lines of the order (details), their product, its category
                .filterables(
                        bind("product", "details.product.name"),
                        bind("category", "details.product.category.name"),
                        bind("quantity", "details.quantity"))
                // allows include=customer, include=details and include=details_product (the product of each line)
                .includables(
                        bind("customer"),
                        bind("details"),
                        bind("details_product", "details.product"))
                .build();
    }
}
```

Sur cette page, `OrderResponse` montre aussi les lignes de la commande. Chaque relation n'est lue que si le client l'a demandée, ce que `query.includes(chemin)` dit. `query.includes("details")` est vrai avec `include=details` et aussi avec `include=details_product`, dont le chemin passe par `details` :

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import java.util.List;

record OrderResponse(Integer id, String customer, List<Line> details) {

    static OrderResponse from(Order order, ParsedQuery<Order> query) {
        // each relation is read only if the URL asked for it
        boolean withCustomer = query.includes("customer") && order.getCustomer() != null;
        boolean withProduct = query.includes("details.product");
        return new OrderResponse(
                order.getId(),
                withCustomer ? order.getCustomer().getCompanyName() : null,
                query.includes("details") ? order.getDetails().stream().map(detail -> Line.from(detail, withProduct)).toList() : null);
    }

    record Line(Integer quantity, String product) {

        static Line from(OrderDetail detail, boolean withProduct) {
            return new Line(detail.getQuantity(), withProduct ? detail.getProduct().getName() : null);
        }
    }
}
```

## Comment les relations sont chargées

La relation est chargée dans la même requête SQL que les commandes. Il n'y a pas de requête SQL de plus par commande.

Une relation multiple n'est pas jointe à la requête de la page. Hibernate la charge quand ta réponse la lit, en une seule requête SQL pour toutes les commandes de la page (sur PostgreSQL : `where d1_0.order_id = any (?)`, avec les numéros des commandes de la page). Une relation multiple de plus, ou un niveau de plus (`details_product`), coûte une requête de plus, jamais une par commande. Deux réglages le permettent :

- `spring.jpa.properties.hibernate.default_batch_fetch_size=50` dans `application.properties`, pour que Hibernate charge les relations multiples de 50 commandes à la fois. Sans lui, il fait une requête par commande. Mets au moins la plus grande taille de page permise.
- la réponse construite pendant que la session Hibernate est ouverte : c'est le cas par défaut avec Spring Boot (`spring.jpa.open-in-view=true`). Si tu le désactives, mets `@Transactional(readOnly = true)` sur la méthode du contrôleur.


## Une partie d'une relation multiple : `@SQLRestriction`

Parfois, le client veut charger seulement une partie d'une relation multiple, par exemple seulement les commandes expédiées de chaque client. Tu déclares cette partie dans l'entité, comme une seconde relation limitée par l'annotation `@SQLRestriction` d'Hibernate :

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    private String id;

    @OneToMany(mappedBy = "customer")
    private List<Order> orders = new ArrayList<>();

    // the same orders, limited by Hibernate to the shipped ones
    @OneToMany(mappedBy = "customer")
    @SQLRestriction("status = 'SHIPPED'")
    private List<Order> shippedOrders = new ArrayList<>();

    protected Customer() {}

    public String getId() {
        return id;
    }

    public List<Order> getOrders() {
        return orders;
    }

    public List<Order> getShippedOrders() {
        return shippedOrders;
    }
}
```

L'URL la demande comme toute autre relation, déclarée par `bind` :

```java
package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default UrlQueryDeclaration<Customer> urlQuery() {
        return UrlQuery.of(Jpa.model(Customer.class))
                // allows include=orders (all the orders) and include=shipped_orders (the shipped ones)
                .includables(
                        bind("orders"),
                        bind("shipped_orders"))
                .build();
    }
}
```

`bind("shipped_orders")` lit le champ `shippedOrders`. `GET /customers?include=shipped_orders` rend « Bon app' » avec la seule commande 3, alors qu'il a trois commandes : les commandes 4 et 12 ne sont pas expédiées. La relation `shipped_orders` se charge comme toute [relation multiple](/fr/relations#une-relation-multiple), après la page. La relation `orders` garde toutes les commandes.

Quand la condition vient de l'URL, par exemple un statut choisi par le client, pose un `@Filter` sur la relation multiple et allume-le avec `hibernateFilter` : voir [Allumer un filtre Hibernate](/fr/hibernate-filter).

