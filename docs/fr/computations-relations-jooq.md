# Calculs d'une relation avec jOOQ

Cette page complète [Calculs d'une relation](/fr/computations-relations) avec ce qui est propre à jOOQ : le code, et le fait que les commandes ne demandent pas de seconde requête.

## Le code de cette page

La relation est déclarée par `bind`, puis ses calculs par la seconde forme de `includables`. Depuis les clients, la relation vers leurs commandes s'écrit par le nom de la table qui pointe vers eux : `orders`.

```java
package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class CustomerComputations {

    static UrlQueryDeclaration<Record> customers(Table<Record> customers) {
        return UrlQuery.of(Jooq.model(customers))
                // allows sort=company_name, because the example URL writes it
                .sortables(bind("company_name"))
                // allows include=orders
                .includables(bind("orders"))
                // allows include=orders.details_count and orders.max_price, computed for each order
                .includables("orders",
                        includable.count("details_count", "order_details"),
                        includable.max("max_price", "order_details.unit_price"))
                .build();
    }
}
```

`GET /customers?include=orders,orders.details_count&sort=company_name` rend, pour « 100% Fruit_Market », ses commandes 7, 8 et 9 avec 2, 2 et 3 lignes.

## Une seule requête

Avec JPA, les commandes sont lues dans une seconde requête. Avec jOOQ, `Translator.of(query).columns()` rend déjà une colonne `orders` : ses lignes sont les commandes du client, avec le calcul demandé dans chacune. Tu lis cette colonne dans la ligne du client, avec `row.get("orders", Result.class)`, sans second appel à la base.

## Ce qui est refusé dans `urlQuery()`

Les mêmes fautes sont refusées : des calculs sous une relation que `includables` ne déclare pas, et autre chose qu'un calcul sous une relation.
