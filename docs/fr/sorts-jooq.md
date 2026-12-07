# Tris avec jOOQ

Ce que le client écrit dans `sort` est expliqué dans [Tris](/fr/sorts).

## Le code de cette page

La déclaration part d'une table, et les chemins suivent ses colonnes et ses clés étrangères : `customer.company_name` passe par la clé étrangère `customer_id` de la commande, puis par la colonne `company_name` du client.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderSorts {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        return QueryDeclaration.of(Jooq.model(orders))
                // allows sort=freight, sort=order_date, and sort=company (the company name of the customer)
                .sortables(
                        bind("freight"),
                        bind("order_date"),
                        bind("company", "customer.company_name"))
                // the sort when the URL has none: the newest first
                .defaultSort("-order_date")
                .build();
    }
}
```

Le dépôt, le contrôleur et l'exécution sont ceux de [Démarrer avec jOOQ](/fr/start-jooq). `query.orders()` rend le tri : celui du client, puis la clé primaire de la table, pour qu'une ligne ne passe jamais sur deux pages.

## Le tri et la clé primaire

La clé primaire est celle que jOOQ lit dans la table. Si ta requête regroupe les lignes (`group by`) et utilise `query.orders()`, ce tri contient aussi la clé primaire, qui n'a pas sa place dans un `group by`. Dans ce cas, écris ton propre ordre.

## Un tri à toi : `custom`

Un tri à toi reçoit la table et le sens, et rend un `SortField` de jOOQ :

```java
package com.example.northwind.customer;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;

class CustomerSorts {

    static QueryDeclaration<Record, Query<Record>> customers(Table<Record> customers) {
        return QueryDeclaration.of(Jooq.model(customers))
                .sortables(
                        bind("company_name"),
                        // your own sort: sort=name_length, or sort=-name_length when ascending is false
                        custom("name_length", (table, ascending) -> ascending
                                ? DSL.length(table.field("company_name", String.class)).asc()
                                : DSL.length(table.field("company_name", String.class)).desc()))
                .build();
    }
}
```

`table` est la table des clients, et `ascending` vaut `true` pour `sort=name_length` et `false` pour `sort=-name_length`. `GET /customers?sort=name_length` rend `BONAP`, `ERNSH`, `HANAR`, `FRUIT`, puis `ALFKI`. Un tri écrit pour JPA ne compile pas dans une déclaration jOOQ.
