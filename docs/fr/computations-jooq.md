# Calculs avec jOOQ

Cette page complète [Calculs](/fr/computations) avec ce qui est propre à jOOQ : le code, la condition de `where`, et le calcul à toi.

## Le code de cette page

Les calculs se déclarent avec `includable`, importé de `Jooq`. Les chemins suivent les tables et les colonnes : `order_details.quantity` additionne la colonne `quantity` des lignes de la commande.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderComputations {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        return UrlQuery.of(Jooq.model(orders))
                // allows sort=order_date, because the example URL writes it
                .sortables(bind("order_date"))
                // computed values: include=details_count asks for the number of lines of each order
                .includables(
                        includable.count("details_count", "order_details"),
                        includable.sum("quantity_total", "order_details.quantity"))
                .build();
    }
}
```

`GET /orders?include=details_count,quantity_total&sort=order_date` rend, pour les trois premières commandes, 2 lignes et 14 articles, 3 lignes et 31 articles, 1 ligne et 5 articles. `Translator.of(query).columns()` ajoute ces deux valeurs à la requête : tu les lis dans la ligne que jOOQ rend, sous le nom que le client a écrit, avec `row.get("details_count", Integer.class)`.

## Compter seulement certaines lignes : `where`

`where(…)` reçoit la table des lignes comptées (`line`) et rend une `Condition` de jOOQ :

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderBigLines {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        return UrlQuery.of(Jooq.model(orders))
                // include=big_lines: the number of lines of 10 items or more of each order
                .includables(
                        includable.count("big_lines", "order_details")
                                .where(line -> line.field("quantity", Integer.class).ge(10)))
                .build();
    }
}
```

`big_lines` compte, pour chaque commande, ses lignes de 10 articles ou plus. `where` crée un nouveau calcul : celui sur lequel tu l'appelles ne change pas.

## Un calcul à toi : `includable.custom`

Pour une valeur qui n'est ni un compte ni une somme, tu écris l'expression jOOQ toi-même. Elle reçoit la table de la commande (`table`) et un `context`, et rend un `Field` de jOOQ :

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import java.math.BigDecimal;
import org.jooq.Record;
import org.jooq.Table;

class OrderDoubleFreight {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        return UrlQuery.of(Jooq.model(orders))
                // include=double_freight: the freight of the order, times 2
                .includables(
                        includable.custom("double_freight",
                                (table, context) -> table.field("freight", BigDecimal.class).mul(2)))
                .build();
    }
}
```

## Trier ou filtrer sur un calcul

La bibliothèque ne trie pas et ne filtre pas sur un calcul : c'est ta requête qui le fait.

## Ce qui n'existe pas avec jOOQ

- La condition de `where` est une `Condition` de jOOQ, pas une `PredicateSpecification` de Spring Data.
- Le calcul à toi ne reçoit pas de `CriteriaBuilder` : il écrit une expression jOOQ.
- Un calcul écrit pour JPA ne compile pas dans une déclaration jOOQ.
