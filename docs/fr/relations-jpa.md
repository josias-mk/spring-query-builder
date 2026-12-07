# Relations avec JPA

Ce que le client écrit avec `include` est expliqué dans [Relations](/fr/relations).

## Le code de cette page

Les exemples utilisent ce dépôt, sauf la dernière partie. Le contrôleur est celui de [Démarrer avec JPA](/fr/start-jpa).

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

Sur cette page, `OrderResponse` montre aussi les lignes de la commande. Chaque relation n'est lue que si elle est chargée, ce que `Hibernate.isInitialized(…)` dit : la réponse regarde l'entité, pas l'URL. `include=details` charge les lignes ; `include=details_product` charge les lignes et le produit de chacune, donc les deux rendent les lignes :

```java
package com.example.northwind.order;

import java.util.List;
import org.hibernate.Hibernate;

record OrderResponse(Integer id, String customer, List<Line> details) {

    static OrderResponse from(Order order) {
        // each relation is read only if it is loaded
        boolean withCustomer = order.getCustomer() != null && Hibernate.isInitialized(order.getCustomer());
        return new OrderResponse(
                order.getId(),
                withCustomer ? order.getCustomer().getCompanyName() : null,
                Hibernate.isInitialized(order.getDetails()) ? order.getDetails().stream().map(Line::from).toList() : null);
    }

    record Line(Integer quantity, String product) {

        static Line from(OrderDetail detail) {
            boolean withProduct = Hibernate.isInitialized(detail.getProduct());
            return new Line(detail.getQuantity(), withProduct ? detail.getProduct().getName() : null);
        }
    }
}
```

Le service passe `query.specification()` à `findAll` du dépôt. Voici son code ; le chargement des relations multiples est expliqué dans la section « Comment les relations sont chargées », plus bas :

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

## Comment les relations sont chargées

La relation est chargée dans la même requête SQL que les commandes. Il n'y a pas de requête SQL de plus par commande.

Une relation multiple relie une commande à plusieurs éléments : `details` sont les lignes d'une commande. Elle n'est pas jointe à la requête de la page. Si elle l'était, la base lirait les lignes de toutes les commandes avant de couper la page. `findAll` rend donc d'abord la page de commandes. Juste après, la bibliothèque lit les `details` de ces commandes, en une seule requête. Sans `include`, une page de commandes fait 2 requêtes : la page, puis le nombre total. Pour `GET /orders?include=details`, une page de 5 commandes en fait 3 : la requête des `details` s'ajoute. Si la page rend plus de 500 commandes, les `details` sont lus par tranches de 500 commandes : une requête de plus par tranche. Une deuxième relation multiple ajoute une requête de plus. Un niveau de plus (`include=details_product` : le produit de chaque ligne) n'en ajoute aucune. Aucun réglage d'Hibernate n'est nécessaire.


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

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default QueryDeclaration<Customer, Query<Customer>> declaration() {
        return QueryDeclaration.of(Jpa.model(Customer.class))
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

