# Sommes et regroupements avec jOOQ

Cette page complète [Sommes et regroupements](/fr/totals) avec ce qui est propre à jOOQ : le code, et l'absence de piège.

## Le code de cette page

Avec jOOQ, ta requête est déjà une requête jOOQ : tu y mets `groupBy` et la condition de l'URL, `Translator.of(query).filters()`, qui est une `Condition` de jOOQ.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jooq.Translator;
import java.math.BigDecimal;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;

class OrderTotals {

    private final DSLContext dsl;
    private final Table<Record> orders;

    OrderTotals(DSLContext dsl, Table<Record> orders) {
        this.dsl = dsl;
        this.orders = orders;
    }

    Map<String, BigDecimal> freightByCustomer(ParsedQuery<Record> query) {
        Field<String> customer = orders.field("customer_id", String.class);
        // the grouping is yours: the sum of the freight of each customer
        Field<BigDecimal> total = DSL.sum(orders.field("freight", BigDecimal.class));
        return dsl.select(customer, total)
                .from(orders)
                // the filters of the URL apply before the grouping
                .where(Translator.of(query).filters())
                .groupBy(customer)
                .fetchMap(customer, total);
    }
}
```

Le contrôleur l'appelle avec la requête lue, comme n'importe quelle méthode. `GET /orders/freight-by-customer?filter[status]=SHIPPED` rend `{"ALFKI":95.48,"BONAP":12.50,"ERNSH":140.00,"FRUIT":67.30,"HANAR":33.10}`. `filter[country]=France` garde les deux clients français.

## Pas de piège de `@Query`

Avec Spring Data, une méthode `@Query` qui reçoit la condition l'ignore sans erreur. Avec jOOQ, la condition est une pièce de ta requête : elle est toujours appliquée. Le client ne choisit pas le regroupement ; le tri et la page ne s'appliquent que si ta requête les reçoit.
