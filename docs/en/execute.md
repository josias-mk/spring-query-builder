# Execute with Spring Data

Spring Query Builder returns two standard objects, a `Specification` and a `Sort`. Spring Data does all the execution.

| Need | Call |
|---|---|
| a page | `findAll(query.where().and(…), pageRequest)` |
| one row, with its requested relations | `findOne(query.where().and(theRow).and(…))` |
| a projected list, the first row, a count | `findBy(query.where(), q -> q.as(…).page(pageRequest))`, `q.first()`, `q.count()` |
| sums or groupings | a method of a custom repository fragment that receives `query.where().and(…)` and applies it with `toPredicate` (Spring Data does not group) |

The relations asked by `include` are loaded by `where()` when Spring Data reads entities (`findAll`, `findOne`, `findBy(…).first()`, `.page()` of the entity). A count, an `exists` and a projection ignore them.

## Pagination

The library does not read `page` or `paginate`. Spring Data's web support reads them into a `Pageable`, with names you set in `application.properties` (see the example): `spring.data.web.pageable.size-parameter`, `page-parameter`, `one-indexed-parameters` and `max-page-size`.

To apply the order read by the library, build the page request from Spring's page and the library's sort:

```java
PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
```

If two rows have the same value for the sort key, their order between two pages is not defined: add a unique key last, for example `defaultSort("-order_date", "id")` with `sortable(bind("id"))`.

## Add a condition

A condition of the application (a `Specification`) is joined to `where()` with `and`. A custom method receives it the same way.

## Read only some columns

When the declaration has `selectable(…)` ([Declare](/en/declare#choose-the-columns)), the client asks for columns with `fields=id,freight`. Spring Data's `findAll` reads whole entities, so the application writes a small query that returns a `Tuple` and uses three things from the library: `query.selections(root)` (the columns), `query.where()` and `query.orders(root, cb)` (every sort of the URL, those of your own too).

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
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
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class OrderColumnsController {

    private final EntityManager entityManager;

    OrderColumnsController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    @GetMapping("/orders/columns")
    List<Map<String, Object>> columns(JpaParsedQuery<Order> query, Pageable pageable) {
        if (query.fields().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields is required");
        }
        return query.withHibernateFilters(entityManager, () -> read(query, pageable));
    }

    private List<Map<String, Object>> read(JpaParsedQuery<Order> query, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>(query.selections(root));
        selections.addAll(query.computedSelections(root, cq, cb));
        cq.select(cb.tuple(selections))
                .where(query.where().toPredicate(root, cq, cb))
                .orderBy(query.orders(root, cb));
        return entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList()
                .stream()
                .map(OrderColumnsController::row)
                .toList();
    }

    private static Map<String, Object> row(Tuple tuple) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            row.put(element.getAlias(), tuple.get(element.getAlias()));
        }
        return row;
    }
}
```

`GET /orders/columns?fields=id,freight,status&sort=-order_date&paginate=1` answers `[{"id": 12, "freight": 70.0, "status": "NEW"}]`: the keys are the names of the URL, in the order of the URL. The filters, the sorts and the page apply to columns that are not selected.

- Only the selected columns are read: the SQL is `select o1_0.id, o1_0.freight … from orders o1_0`, without the other columns of the entity.
- `include` loads nothing here: the query returns columns, not entities. It says which relations may add columns: `GET /orders/columns?include=customer&fields=id,freight&fields[customer]=id,company_name&sort=-order_date&paginate=2` answers

```json
[{"id": 12, "freight": 70.0, "customer.id": "BONAP", "customer.company_name": "Bon app'"},
 {"id": 11, "freight": 5.0, "customer.id": "ALFKI", "customer.company_name": "Alfreds Futterkiste"}]
```

- The relation is joined once, in the same query, and a sort on the same relation reuses that join. The columns of a relation are named `relation.field`; the application can nest them in its own answer.
- A column without a value is `null` in the `Tuple`. The example application leaves it out of its answers because of `spring.jackson.default-property-inclusion=non_null`.
- The total of a page is a count query of your own, with `query.where()` as for any other query.

## Add computations

When the declaration has computations ([Declare](/en/declare#computations)), `include=details_count,quantity_total` adds them to each row. `query.computedSelections(root, cq, cb)` gives their JPA selections, and the controller above adds them next to the columns (the two lines that build `selections`). `GET /orders/columns?fields=id&include=details_count,quantity_total&sort=order_date&paginate=3` answers

```json
[{"id": 1, "details_count": 2, "quantity_total": 14},
 {"id": 2, "details_count": 3, "quantity_total": 31},
 {"id": 3, "details_count": 1, "quantity_total": 5}]
```

- A computation is one more expression of the same query: one SQL statement reads the columns and the computations together, with the filters, the sort and the page as usual. A sort or a filter on a computation is written by the application with the selection: `cb.desc((Expression<?>) selection)`.
- `include=details_count` loads no relation, and `where()` adds no fetch for it. With `include=details,details_count` in an entity query (`findAll(query.where(), …)`), `details` is loaded and the computation is simply not read.
- An empty set gives `count` 0 and `exists` false, and `sum`, `min`, `max` and `avg` give `null` (left out of the answer of the example, like every `null`).
- A filter of the Hibernate session (`@Filter`) set on the relation restricts the computation too. With `minQuantity=10` enabled, the order 1 has two lines in the database, its loaded list holds one and `details_count` is 1.
- A list loaded by a fetch join and a page in the same query give a wrong page (a line per row, so an order twice): read the computations of a list as below.

### The computations of the items of a relation

`orders.details_count` is a computation of each order of a customer. The page of customers comes first, then the orders of those customers in a second query, with their computations: `query.computedRelations()` lists the relations whose computations are asked, and `query.computedSelections(relation, root, cq, cb)` gives the selections for the root of that second query. The page keeps its size whatever the number of orders, because the orders are read apart. Two queries in all, three with one more level.

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CustomerOrdersController {

    private final EntityManager entityManager;

    CustomerOrdersController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @GetMapping("/customers/with-orders")
    List<Map<String, Object>> withOrders(JpaParsedQuery<Customer> query, Pageable pageable) {
        if (query.fields().stream().noneMatch(field -> field.name().equals("id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields must contain id");
        }
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Customer> root = cq.from(Customer.class);
        cq.select(cb.tuple(query.selections(root)))
                .where(query.where().toPredicate(root, cq, cb))
                .orderBy(query.orders(root, cb));
        List<Tuple> customers = entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();
        boolean withOrders = query.includes().stream().anyMatch(include -> include.name().equals("orders"));
        Map<String, List<Map<String, Object>>> orders =
                withOrders ? ordersOf(query, customers.stream().map(row -> row.get("id", String.class)).toList()) : Map.of();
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

    private Map<String, List<Map<String, Object>>> ordersOf(JpaParsedQuery<Customer> query, List<String> customerIds) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> order = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(order.get("customer").get("id").alias("customer_id"));
        selections.add(order.get("id").alias("id"));
        for (ComputedRelation relation : query.computedRelations()) {
            if (relation.relation().equals("orders")) {
                selections.addAll(query.computedSelections(relation, order, cq, cb));
            }
        }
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

`GET /customers/with-orders?fields=id,company_name&include=orders,orders.details_count` answers, for the customer ALFKI, the orders 1, 2 and 11 with `details_count` 2, 3 and 2:

```json
{"id": "ALFKI", "company_name": "Alfreds Futterkiste",
 "orders": [{"id": 1, "details_count": 2},
            {"id": 2, "details_count": 3},
            {"id": 11, "details_count": 2}]}
```

- `include=orders` alone lists the orders with their `id` and no computation. `orders.details_count` without `orders` in the same `include` is validated and ignored, like `fields[customer]` without `include=customer`.
- A parent without a child has an empty list: the second query returns nothing for it, and an empty list of parents gives `where 1=0`, with no error.
- A parent that is `null` in a key list is harmless: a `null` in an `in (…)` matches nothing.

## Sums and groupings: a method of your own

Spring Data cannot group rows. When you need a sum per customer, a count per country or any `group by`, you write the method yourself and give it `query.where()`. The filters of the URL then apply to your grouping.

The example below returns the freight total of each customer, for the orders the URL selects. It takes four small files.

**1. The method you want.** You choose its return type; here a `Map` from customer id to total.

```java
package com.example.northwind.order;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

interface FreightTotals {

    Map<String, BigDecimal> freightByCustomer(Specification<Order> where);
}
```

**2. Its body.** The class is named like the interface plus `Impl`: Spring Data finds it by that name. It talks to JPA through the `EntityManager` and applies the `Specification` with `toPredicate`.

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
        cq.multiselect(root.get("customer").get("id").alias("customer"), cb.sum(root.<BigDecimal>get("freight")).alias("total"))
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

**3. The repository** gets the method next to its own.

```java
interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order>, FreightTotals {}
```

**4. The controller** calls it directly, like any repository method. `orders` is the injected `OrderRepository`.

```java
@GetMapping("/orders/freight-by-customer")
Map<String, BigDecimal> freightByCustomer(JpaParsedQuery<Order> query) {
    return orders.freightByCustomer(query.where());
}
```

What the Northwind data answers:

| URL | Answer |
|---|---|
| `/orders/freight-by-customer?filter[status]=SHIPPED` | `{ALFKI=95.48, BONAP=12.5, ERNSH=140.0, FRUIT=67.3, HANAR=33.1}` |
| `/orders/freight-by-customer` | `{ALFKI=95.48, BONAP=91.25, ERNSH=140.0, FRUIT=87.29, HANAR=33.1}` (BONAP also counts its orders that are not shipped) |
| `/orders/freight-by-customer?filter[debtor]=1` | 400: `debtor` is not declared, and your method is never called |

Good to know:

- The library never calls your method. It only gives you `query.where()` and `query.sort()`.
- Your method returns a `Map`, not entities, so `include` has no effect on it. Sort and page are not applied for you either.

### Other ways, and one trap

Two other forms were tried on PostgreSQL. Both are fine in their own limits:

- A `default` method in the repository interface that calls `findAll(where)` and adds up in Java gives the same totals. It loads every selected row, so it suits small result sets.
- A `@Query` whose condition is written in the query (`where o.status = :status`) groups in the database, but the filters of the URL do not reach it.

Do not pass a `Specification` as a parameter of a `@Query` method. Spring Data accepts it without any error and ignores it: with `filter[status]=SHIPPED`, the totals of BONAP and FRUIT came out as `91.25` and `87.29`, the totals of all their orders.
