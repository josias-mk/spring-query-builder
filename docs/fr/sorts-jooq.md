# Tris avec jOOQ

Cette page complète [Tris](/fr/sorts) avec ce qui est propre à jOOQ : le code, la clé primaire, et le tri à toi.

## Le code de cette page

La déclaration part d'une table, et les chemins suivent ses colonnes et ses clés étrangères : `customer.company_name` passe par la clé étrangère `customer_id` de la commande, puis par la colonne `company_name` du client.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderSorts {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        return UrlQuery.of(Jooq.model(orders))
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

Le dépôt, le contrôleur et l'exécution sont ceux de [Démarrer avec jOOQ](/fr/start-jooq). `Translator.of(query).orderBy()` rend le tri : celui du client, puis la clé primaire de la table, pour qu'une ligne ne passe jamais sur deux pages.

## Le tri et la clé primaire

La clé primaire est celle que jOOQ lit dans la table. Si ta requête regroupe les lignes (`group by`) et utilise `orderBy()`, ce tri contient aussi la clé primaire : dans ce cas, écris ton propre ordre.

## Un tri à toi : `custom`

Un tri à toi reçoit la table et le sens, et rend un `SortField` de jOOQ :

```java
package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.custom;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;

class CustomerSorts {

    static UrlQueryDeclaration<Record> customers(Table<Record> customers) {
        return UrlQuery.of(Jooq.model(customers))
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
