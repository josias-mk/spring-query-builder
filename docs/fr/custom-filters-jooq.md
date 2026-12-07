# Filtre à toi avec jOOQ

L'idée d'un filtre à toi est expliquée dans [Écrire ton propre filtre](/fr/custom-filters).

## Le code de cette page

Un filtre à toi reçoit la valeur déjà convertie, dans le type écrit dans la fonction (`Boolean`, `LocalDate`), et rend une `Condition` de jOOQ. `convert(…)` et `validate(…)` sont expliqués dans [Écrire ton propre filtre](/fr/custom-filters).

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import java.time.LocalDate;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;

class OrderFilters {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        // the columns of the table, read by name and type
        Field<String> status = orders.field("status", String.class);
        Field<LocalDate> orderDate = orders.field("order_date", LocalDate.class);
        return QueryDeclaration.of(Jooq.model(orders))
                .filterables(
                        // the text true or false becomes a Boolean, then your lambda gives the jOOQ condition
                        custom("shipped", (Boolean shipped) -> shipped ? status.eq("SHIPPED") : status.ne("SHIPPED")),
                        // the text of the date becomes a LocalDate, and your check refuses the other years with a 422 error
                        custom("ordered_from", (LocalDate date) -> orderDate.ge(date))
                                .validate(date -> date.getYear() == 2026, "the date must be in 2026"))
                .build();
    }
}
```

- `filter[shipped]=true` rend les commandes expédiées : 1, 2, 3, 5, 7, 8, 10 et 11. `filter[shipped]=false` rend les 4 autres : 4, 6, 9 et 12.
- `filter[ordered_from]=2026-06-01` rend les commandes 10, 11 et 12.
- `filter[ordered_from]=2025-06-01` est refusé par une erreur 422 avec ton message, `the date must be in 2026`. `filter[ordered_from]=yesterday` est refusé aussi : `unreadable value: yesterday`.

Le code du filtre s'écrit avec les champs de la table (`orders.field("status", String.class)`) et les mots de jOOQ.

## Ce qui n'existe pas avec jOOQ

- Un filtre en classe (`JpaFilterQuery`) : le filtre en une fonction suffit, avec `convert(…)` et `validate(…)`.
- Un filtre écrit avec les getters d'une entité (`field(Order::getShippedDate)`) : jOOQ n'a pas d'entité. Écris la condition avec les champs de la table.
- `hibernateFilter` : c'est une fonction d'Hibernate.

Un filtre écrit pour JPA ne compile pas dans une déclaration jOOQ.
