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

If two rows have the same value for the sort key, their order between two pages is not defined: add a unique key last, for example `defaultSort("-order_date", "id")` with `sortable(property("id"))`.

## Add a condition

A condition of the application (a `Specification`) is joined to `where()` with `and`. A custom method receives it the same way.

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
