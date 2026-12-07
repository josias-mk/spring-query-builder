# Relations with JPA

What the client writes with `include` is explained in [Relations](/en/relations).

## The code of this page

The examples use this repository, except the last part. The controller is the one of [Getting started with JPA](/en/start-jpa).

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

On this page, `OrderResponse` also shows the lines of the order. Each relation is read only if it is loaded, which `Hibernate.isInitialized(…)` tells: the response looks at the entity, not at the URL. `include=details` loads the lines; `include=details_product` loads the lines and the product of each, so both return the lines:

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

The service passes `query.specification()` to `findAll` of the repository. Here is its code; the loading of the to-many relations is explained in the section "How relations are loaded", further down:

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

## How relations are loaded

The relation is loaded in the same SQL query as the orders. There is no extra SQL query per order.

A to-many relation links an order to several elements: `details` are the lines of an order. It is not joined to the query of the page. If it were, the database would read the lines of every order before cutting the page. `findAll` therefore returns the page of orders first. Right after, the library reads the `details` of these orders, in a single query. Without `include`, a page of orders runs 2 queries: the page, then the total count. For `GET /orders?include=details`, a page of 5 orders runs 3: the query of the `details` is added. If the page returns more than 500 orders, the `details` are read in batches of 500 orders: one more query per batch. A second to-many relation adds one more query. One more level (`include=details_product`: the product of each line) adds none. No Hibernate setting is needed.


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

`bind("shipped_orders")` reads the `shippedOrders` field. `GET /customers?include=shipped_orders` returns "Bon app'" with order 3 only, although it has three orders: orders 4 and 12 are not shipped. The `shipped_orders` relation loads like any [to-many relation](/en/relations#a-to-many-relation), after the page. The `orders` relation keeps all the orders.

When the condition comes from the URL, for example a status chosen by the client, put a `@Filter` on the to-many relation and turn it on with `hibernateFilter`: see [Turn on a Hibernate filter](/en/hibernate-filter).

