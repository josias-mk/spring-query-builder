# Relations with JPA

This page completes [Relations](/en/relations) with what is specific to Spring Data JPA: the code, how relations are loaded, and relations limited by `@SQLRestriction`.

## The code of this page

The examples use this repository, except the last part. The controller is the one of [Getting started with JPA](/en/start-jpa).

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

On this page, `OrderResponse` also shows the lines of the order. Each relation is read only if the client asked for it, which `query.includes(path)` tells. `query.includes("details")` is true with `include=details` and also with `include=details_product`, whose path goes through `details`:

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

## How relations are loaded

The relation is loaded in the same SQL query as the orders. There is no extra SQL query per order.

A to-many relation is not joined to the query of the page. Hibernate loads it when your response reads it, in a single SQL query for all the orders of the page (on PostgreSQL: `where d1_0.order_id = any (?)`, with the numbers of the orders of the page). One more to-many relation, or one more level (`details_product`), costs one more query, never one per order. Two settings make this work:

- `spring.jpa.properties.hibernate.default_batch_fetch_size=50` in `application.properties`, so that Hibernate loads the to-many relations of 50 orders at a time. Without it, it runs one query per order. Set at least the largest page size allowed.
- the response built while the Hibernate session is open: this is the default with Spring Boot (`spring.jpa.open-in-view=true`). If you turn it off, put `@Transactional(readOnly = true)` on the controller method.


## Part of a to-many relation: `@SQLRestriction`

Sometimes the client wants to load only part of a to-many relation, for example only the shipped orders of each customer. You declare this part in the entity, as a second relation limited by Hibernate's `@SQLRestriction` annotation:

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

The URL asks for it like any other relation, declared with `bind`:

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

`bind("shipped_orders")` reads the `shippedOrders` field. `GET /customers?include=shipped_orders` returns "Bon app'" with order 3 only, although it has three orders: orders 4 and 12 are not shipped. The `shipped_orders` relation loads like any [to-many relation](/en/relations#a-to-many-relation), after the page. The `orders` relation keeps all the orders.

When the condition comes from the URL, for example a status chosen by the client, put a `@Filter` on the to-many relation and turn it on with `hibernateFilter`: see [Turn on a Hibernate filter](/en/hibernate-filter).

