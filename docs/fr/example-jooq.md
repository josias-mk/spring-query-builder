# Un exemple complet avec jOOQ

Cette page complète [Un exemple complet](/fr/example) avec le même parcours écrit avec jOOQ. Elle réutilise les fichiers de [Démarrer avec jOOQ](/fr/start-jooq) : l'application, le contrôleur, `OrderResponse` et le gestionnaire d'erreurs. Un seul fichier change, la déclaration de ce que l'URL peut demander, qui ajoute les frais de port :

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Table;

class OrderQueries {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderQueries(DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration("orders")
    UrlQueryDeclaration<Record> urlQuery() {
        return UrlQuery.of(Jooq.model(orders))
                // what the client may write in filter[...]; only equality and gt are allowed on the freight
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("country", "customer.country"),
                        bind("freight").operators(GREATER_THAN))
                // what the client may write in sort
                .sortables(bind("order_date"), bind("freight"))
                // what the client may write in include
                .includables(bind("customer"))
                .build();
    }
}
```

Le client ouvre la première page, de deux commandes, des commandes des clients français dont les frais de port dépassent 20, les plus récentes d'abord, avec leur client :

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date
```

Avec une page de deux lignes (`limit(2)` dans la requête du dépôt), le contrôleur rend les commandes 12 et 8, chacune avec son client.

## Ce que l'API répond

| Requête HTTP | Réponse |
|---|---|
| `/orders?filter[status]=SHIPPED&filter[country]=France&sort=-order_date&include=customer` | les commandes 8, 7 et 3, chacune avec son client |
| `/orders?filter[country]=France` | les commandes des clients français (le filtre traverse la clé étrangère `customer`) |
| `/orders?filter[debtor]=57` | 400, filtre inconnu |
| `/orders?filter[freight][lt]=5` | 400, comparaison non permise pour les frais de port |
| `/orders?include=media` | 400, relation absente de la déclaration |
| `/orders?sort=created_at` | 400, tri absent de la déclaration |
| `/orders?filter[order_date][gte]=hier` | 422 sur `filter.order_date` |

Les refus sont les mêmes qu'avec JPA : ils viennent de la bibliothèque, avant la requête.
