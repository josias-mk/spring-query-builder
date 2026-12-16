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

## Un filtre en classe : `JooqFilterQuery`

Quand le filtre a plusieurs étapes, une classe les range mieux. Tu implémentes `JooqFilterQuery<Valeur>`. Seule `condition` est obligatoire. `convert` et `validate` sont facultatives : sans `convert`, le texte est converti dans le type de la valeur.

Pour `filter[freight_range]=30:70`, la bibliothèque appelle trois méthodes dans cet ordre :

1. `convert("30:70")` transforme le texte de l'URL en valeur : un `Range` de 30 à 70.
2. `validate(range)` vérifie la valeur. Une `IllegalArgumentException` lancée ici donne une erreur 422 avec son message.
3. `condition(range)` transforme la valeur en `Condition` jOOQ.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jooq.JooqFilterQuery;
import java.math.BigDecimal;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;

final class FreightRange implements JooqFilterQuery<FreightRange.Range> {

    record Range(BigDecimal min, BigDecimal max) {}

    private final Field<BigDecimal> freight;

    FreightRange(Table<Record> orders) {
        this.freight = orders.field("freight", BigDecimal.class);
    }

    // 1. le texte 30:70 devient un Range
    @Override
    public Range convert(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("expected min:max, for example 30:70");
        }
        return new Range(new BigDecimal(parts[0]), new BigDecimal(parts[1]));
    }

    // 2. le Range est vérifié : une erreur ici donne un 422
    @Override
    public void validate(Range range) {
        if (range.min().compareTo(range.max()) > 0) {
            throw new IllegalArgumentException("the minimum must not exceed the maximum");
        }
    }

    // 3. le Range devient la condition : le fret est entre les deux nombres
    @Override
    public Condition condition(Range range) {
        return freight.between(range.min(), range.max());
    }
}
```

La déclaration donne une instance de la classe à `custom` :

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import io.github.josiasmk.querybuilder.jooq.Query;
import org.jooq.Record;
import org.jooq.Table;

class OrderRanges {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        return QueryDeclaration.of(Jooq.model(orders))
                .filterables(custom("freight_range", new FreightRange(orders)))
                .build();
    }
}
```

- `filter[freight_range]=30:70` rend les commandes 2, 8, 10 et 12, dont le fret vaut 61.02, 45.30, 33.10 et 70.00.
- `filter[freight_range]=30` n'a pas de deux-points : `convert` lance une `IllegalArgumentException`, et le client reçoit une erreur 422 avec son message, `expected min:max, for example 30:70`.
- `filter[freight_range]=70:30` a un minimum au-dessus du maximum : `validate` le refuse par une erreur 422 avec son message, `the minimum must not exceed the maximum`.

## Ce qui n'existe pas avec jOOQ

- Un filtre écrit avec les getters d'une entité (`field(Order::getShippedDate)`) : jOOQ n'a pas d'entité. Écris la condition avec les champs de la table.
- `hibernateFilter` : c'est une fonction d'Hibernate.

Un filtre écrit pour JPA ne compile pas dans une déclaration jOOQ.
