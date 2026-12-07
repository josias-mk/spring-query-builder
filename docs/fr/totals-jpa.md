# Sommes et regroupements avec JPA

Le principe est dans [Sommes et regroupements](/fr/totals).

## Le code de cette page

Il tient en cinq fichiers.

**1. La méthode voulue.** Tu choisis ce qu'elle rend. Ici, un dictionnaire : l'identifiant du client, puis son total.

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

**2. Son corps.** La classe porte le nom de l'interface suivi de `Impl` : Spring Data la trouve grâce à ce nom. Elle écrit la requête JPA avec l'`EntityManager`, et applique la condition de l'URL avec `where.toPredicate(…)`.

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

**3. Le dépôt** reçoit cette méthode en plus des siennes : `FreightTotals` s'ajoute à la liste de ses interfaces. Sa `declaration()` dit quels filtres le client peut écrire.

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

**4. Le service** traduit l'URL en condition et appelle la méthode du dépôt.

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

**5. Le contrôleur** passe l'URL lue au service.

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

## Pourquoi pas une méthode `@Query`

Une méthode `@Query` contient une requête écrite en texte (JPQL), qui ne change pas. Spring Data ne peut pas y ajouter la condition de l'URL. Si tu lui passes `query.specification()` en argument, il l'accepte sans erreur et ne s'en sert pas : le résultat n'est pas filtré.

Exemple avec `@Query("select o.customer.id, sum(o.freight) from Order o group by o.customer.id")` : `filter[status]=SHIPPED` donne `BONAP` à 91,25 et `FRUIT` à 87,29, les mêmes totaux que sans filtre. Essayé sur PostgreSQL avec Spring Data 2026.0.

C'est pourquoi la requête de cette page est écrite en Java, avec l'`EntityManager` : elle peut appliquer la condition de l'URL. Deux autres façons existent :

- une méthode `default` du dépôt appelle `findAll(where)` et additionne en Java. Elle charge toutes les lignes en mémoire : elle ne convient qu'aux petits résultats ;
- un `@Query` dont la condition est écrite dans son texte (`where o.status = :status`) additionne dans la base, mais les filtres de l'URL ne l'atteignent pas.
