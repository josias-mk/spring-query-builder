# Computations of a relation with JPA

This page gives the JPA code of [Computations of a relation](/en/computations-relations).

## What the code does

The client of the API asks for 2 customers, each with its orders, and for each order its number of lines. The code reads in two steps:

```
query 1   asks : the first 2 customers, sorted by name
          gets : FRUIT, ALFKI

query 2   asks : the orders of FRUIT and ALFKI, with the number of lines of each
          gets : FRUIT order 7 (2 lines), FRUIT order 8 (2), FRUIT order 9 (3),
                 ALFKI order 1 (2), ALFKI order 2 (3), ALFKI order 11 (2)

in Java   puts each order under its customer
          gives: [{"id":"FRUIT", …, "orders":[{"id":7,"details_count":2}, …]},
                  {"id":"ALFKI", …, "orders":[{"id":1,"details_count":2}, …]}]
```

Why two queries: a customer has several orders. Read in one go, the rows of the page would be orders, and `size=2` could return two orders of the same customer instead of two customers.

## Step 1: declare what the URL may ask

The repository declares the computations of a relation with the second form of `includables`: first the name of the relation, as declared in `includables(bind(…))`, then the computations of each of its elements.

Only the two `includables` declarations are the subject of this page. `sortables` and `selectables` are there because the example URL writes `sort=company_name` and `fields=id,company_name`: without them, these two parameters are refused (400).

```java
package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default UrlQueryDeclaration<Customer> urlQuery() {
        return UrlQuery.of(Jpa.model(Customer.class))
                // allows sort=company_name
                .sortables(
                        bind("company_name"))
                // allows fields=id,company_name
                .selectables(
                        bind("id"),
                        bind("company_name", "companyName"))
                // allows include=orders
                .includables(
                        bind("orders"))
                // allows include=orders.details_count and orders.max_price,
                // computed for each order: its number of lines, its highest unit price
                .includables("orders",
                        includable.count("details_count", "details"),
                        includable.max("max_price", "details.unitPrice"))
                .build();
    }
}
```

The paths of the computations start from the element, here from the order: `details` stands for the lines of the order, `details.unitPrice` the price of each line.

## Step 2: read the customers, then their orders

The controller receives `query`, the result of reading the URL. It refuses the call if `id` is missing, then passes `query` to a repository:

```java
package com.example.northwind.customer;

import io.github.mkjosias.querybuilder.ParsedQuery;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CustomerOrdersController {

    private final CustomerOrdersRepository customers;

    CustomerOrdersController(CustomerOrdersRepository customers) {
        this.customers = customers;
    }

    @GetMapping("/customers/with-orders")
    List<Map<String, Object>> withOrders(ParsedQuery<Customer> query, Pageable pageable) {
        // 1. the id is needed to put each order under its customer
        if (query.fields().stream().noneMatch(field -> field.name().equals("id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields must contain id");
        }
        return customers.read(query, pageable);
    }
}
```

The repository runs the two queries, in a read-only transaction. The numbers in the comments are those of the list under the code.

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
class CustomerOrdersRepository {

    private final EntityManager entityManager;

    CustomerOrdersRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    List<Map<String, Object>> read(ParsedQuery<Customer> query, Pageable pageable) {
        // 2. query 1: the customers of the page
        //    selections = columns to read, filters = filters of the URL, orders = sort of the URL
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Customer> root = cq.from(Customer.class);
        cq.select(cb.tuple(Translator.of(query).selections(root)))
                .where(Translator.of(query).filters().toPredicate(root, cq, cb))
                .orderBy(Translator.of(query).orders(root, cb));
        List<Tuple> customers = entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();
        // 3. query 2: only if the URL has include=orders
        boolean withOrders = query.includes().stream().anyMatch(include -> include.name().equals("orders"));
        Map<String, List<Map<String, Object>>> orders =
                withOrders ? ordersOf(query, customers.stream().map(row -> row.get("id", String.class)).toList()) : Map.of();
        // 4. put each order under its customer
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Tuple customer : customers) {
            Map<String, Object> row = row(customer, null);
            if (withOrders) {
                row.put("orders", orders.getOrDefault(customer.get("id", String.class), List.of()));
            }
            rows.add(row);
        }
        return rows;
    }

    // the orders of the given customers, grouped by customer id
    private Map<String, List<Map<String, Object>>> ordersOf(ParsedQuery<Customer> query, List<String> customerIds) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> order = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        // the customer id says under which customer each order goes
        selections.add(order.get("customer").get("id").alias("customer_id"));
        selections.add(order.get("id").alias("id"));
        // the computed values asked in the URL, for example details_count
        for (ComputedRelation relation : query.computedRelations()) {
            if (relation.relation().equals("orders")) {
                selections.addAll(Translator.of(query).computedSelections(relation, order, cq, cb));
            }
        }
        // only the orders of the customers of the page
        cq.select(cb.tuple(selections))
                .where(order.get("customer").get("id").in(customerIds))
                .orderBy(cb.asc(order.get("id")));
        Map<String, List<Map<String, Object>>> byCustomer = new LinkedHashMap<>();
        for (Tuple tuple : entityManager.createQuery(cq).getResultList()) {
            byCustomer
                    .computeIfAbsent(tuple.get("customer_id", String.class), id -> new ArrayList<>())
                    .add(row(tuple, "customer_id"));
        }
        return byCustomer;
    }

    // turns an SQL row into a dictionary for the JSON, without the skipped column
    private static Map<String, Object> row(Tuple tuple, String skipped) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            if (!element.getAlias().equals(skipped)) {
                row.put(element.getAlias(), tuple.get(element.getAlias()));
            }
        }
        return row;
    }
}
```

1. The controller requires the `id` column among the columns read, because it is used to put each order under its customer. Without `fields`, every column of `selectables` is read, `id` included. If `fields` is written without `id`, it answers with a 400 error: `fields=company_name&include=orders` is refused.
2. The repository reads the page of customers, as on the [Columns](/en/columns-jpa) page. `Translator.of(query)` gives the three pieces: the columns to read, the filter of the URL and the sort of the URL.
3. If the client of the API asked for `include=orders`, the repository reads in a second query the orders of these customers only (`in (…)`). `query.computedRelations()` lists the relations whose computations are asked for; `Translator.of(query).computedSelections(relation, order, cq, cb)` gives the computations to read, starting from the order.
4. The repository puts each order under its customer. A customer without orders gets an empty array.

The page counts customers, not orders: `size=2` returns two customers, whatever the number of their orders, because the orders are read separately.
