# Turn on a Hibernate filter: `hibernateFilter`

::: info JPA only
`@Filter` is a Hibernate annotation that puts a filter on an entity. With the JPA module, `hibernateFilter` lets the client turn it on from the URL. The jOOQ module has no equivalent, because jOOQ does not use Hibernate.
:::

Hibernate lets you write a filter directly on the entity, with `@Filter`. This filter is off by default. `hibernateFilter` lets the client turn it on from the URL, with its value. You write neither a condition nor a conversion: both are already on the entity.

A client wants the orders whose freight is at least 20. It writes:

```
GET /orders?filter[min_freight]=20&sort=order_date
```

The API returns orders 1, 2, 5, 7, 8, 10 and 12. Order 9, with a freight of 19.99, is not returned.

## The code of this page

The filter is written on the `Order` entity of Northwind. Here is a version of this entity reduced to the fields this filter uses; the full entity is in [The example model](/en/model):

```java
package com.example.northwind.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

@Entity
@Table(name = "orders")
// Hibernate: the filter minFreight has one parameter, min, and is off by default
@FilterDef(name = "minFreight", parameters = @ParamDef(name = "min", type = BigDecimal.class))
// the condition added to every query on Order while the filter is on
@Filter(name = "minFreight", condition = "freight >= :min")
public class Order {

    @Id
    private Integer id;

    @Column(precision = 10, scale = 2)
    private BigDecimal freight;

    protected Order() {}
}
```

The repository links the URL name, `min_freight`, to the Hibernate filter, `minFreight`:

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.hibernateFilter;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        // filter[min_freight]=20 turns the Hibernate filter minFreight on, with the value 20
                        hibernateFilter("min_freight", "minFreight"))
                // allows sort=order_date, because the example URL writes it
                .sortables(
                        bind("order_date"))
                .build();
    }
}
```

The controller is the one of [Getting started](/en/start-jpa): it has nothing more to write for the filter.

## How the filter is turned on

A `@Filter` filters only if Hibernate has turned it on, with its value, on its session: this is a setting of Hibernate, neither Spring nor your repository does it. Spring Query Builder takes care of it, in three steps:

1. Spring Data evaluates `query.specification()` to build the query: the filter is then turned on, with the value of the URL, on the session of the current transaction.
2. Hibernate runs the query: the filter applies.
3. When the transaction ends, the filter is turned off, even if the transaction fails. So the next HTTP call is not filtered: `GET /orders?sort=order_date` returns the 12 orders.

The Spring Data repository opens itself the transaction the filter needs. While it lasts, everything read is filtered: the page, the total of the page, a second query. If your method is `@Transactional`, this includes the relations loaded afterwards. A JPA query of your own, which calls `query.specification().toPredicate(…)`, must be written inside a transaction.

The transaction is required: without it, Hibernate does not guarantee that the filter turned on and the query go through the same session, and it ignores the filter without saying so. In this case the call is refused: using `query.specification()` with a Hibernate filter outside a transaction throws an `IllegalStateException`.

## What the client may write

- `filter[min_freight]=20` turns the filter on with the value 20.
- The value is converted into the type of the filter parameter, here `BigDecimal`. `filter[min_freight]=abc` answers with a 422 error: `unreadable value: abc`.
- There is no comparison in brackets: `filter[min_freight][gt]=20` is rejected with a 400 error. The comparison is the one written in `@Filter`.
- An empty value, `filter[min_freight]=`, turns nothing on: the response holds the 12 orders.

## The rules

- The Hibernate filter must have exactly one parameter.
- If your application has already turned the same filter on itself, the URL does not change it: it is an `IllegalStateException`.
- The JPA module does not bring Hibernate. An application that uses `hibernateFilter` already has it.
- A `@Filter` on a to-many relation also limits the rows loaded with `include`, page included, if the building of the response happens inside the transaction.
- A `@Filter` on a relation also limits the [computations](/en/computations) on this relation.
