# Sums and groupings with JPA

The principle is in [Sums and groupings](/en/totals).

## The code of this page

It fits in five files.

**1. The wanted method.** You choose what it returns. Here, a map: the id of the customer, then its total.

```java
package com.example.northwind.order;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

interface FreightTotals {

    // where = the filters of the URL, given by query.specification()
    Map<String, BigDecimal> freightByCustomer(Specification<Order> where);
}
```

**2. Its body.** The class has the name of the interface followed by `Impl`: Spring Data finds it by this name. It writes the JPA query with the `EntityManager`, and applies the condition of the URL with `where.toPredicate(…)`.

```java
package com.example.northwind.order;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.data.jpa.domain.Specification;

class FreightTotalsImpl implements FreightTotals {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Map<String, BigDecimal> freightByCustomer(Specification<Order> where) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        // the grouping is yours: the sum of the freight of each customer
        cq.multiselect(root.get("customer").get("id").alias("customer"), cb.sum(root.<BigDecimal>get("freight")).alias("total"))
                // the filters of the URL apply before the grouping
                .where(where.toPredicate(root, cq, cb))
                .groupBy(root.get("customer").get("id"));
        Map<String, BigDecimal> totals = new TreeMap<>();
        for (Tuple row : entityManager.createQuery(cq).getResultList()) {
            totals.put(row.get("customer", String.class), row.get("total", BigDecimal.class));
        }
        return totals;
    }
}
```

**3. The repository** gets this method in addition to its own: `FreightTotals` joins the list of its interfaces. Its `declaration()` says which filters the client may write.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order>, FreightTotals {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        bind("status"),
                        bind("country", "customer.address.country"))
                .build();
    }
}
```

**4. The service** translates the URL into a condition and calls the method of the repository.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class OrderService {

    private final OrderRepository orders;

    OrderService(OrderRepository orders) {
        this.orders = orders;
    }

    Map<String, BigDecimal> freightByCustomer(Query<Order> query) {
        // the library does not call freightByCustomer: it only gives the condition
        return orders.freightByCustomer(query.specification());
    }
}
```

**5. The controller** passes the read URL to the service.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderTotalsController {

    private final OrderService orders;

    OrderTotalsController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/orders/freight-by-customer")
    Map<String, BigDecimal> freightByCustomer(Query<Order> query) {
        return orders.freightByCustomer(query);
    }
}
```

## Why not a `@Query` method

A `@Query` method holds a query written as text (JPQL), which does not change. Spring Data cannot add the condition of the URL to it. If you pass `query.specification()` to it as an argument, it accepts it without an error and does not use it: the result is not filtered.

Example with `@Query("select o.customer.id, sum(o.freight) from Order o group by o.customer.id")`: `filter[status]=SHIPPED` gives `BONAP` at 91.25 and `FRUIT` at 87.29, the same totals as without a filter. Tried on PostgreSQL with Spring Data 2026.0.

This is why the query of this page is written in Java, with the `EntityManager`: it can apply the condition of the URL. Two other ways exist:

- a `default` method of the repository calls `findAll(where)` and adds up in Java. It loads every row into memory: it suits only small results;
- a `@Query` whose condition is written in its text (`where o.status = :status`) adds up in the database, but the filters of the URL do not reach it.
