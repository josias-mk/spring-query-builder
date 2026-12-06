# Relations avec jOOQ

Cette page complète [Relations](/fr/relations) avec ce qui est propre à jOOQ : le code, la façon dont une relation est lue, et ce qui n'existe pas.

## Le code de cette page

La déclaration part d'une table, et les chemins suivent ses colonnes et ses clés étrangères : `order_details` est la table des lignes, `customer` la clé étrangère `customer_id` sans `_id`. Les noms que le client écrit (`customer`, `details`, `details_product`) sont les mêmes qu'avec JPA.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderRepository {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderRepository(org.jooq.DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration("orders")
    UrlQueryDeclaration<Record> urlQuery() {
        return UrlQuery.of(Jooq.model(orders))
                // a dot goes through a foreign key: the lines of the order (order_details), their product, its category
                .filterables(
                        bind("product", "order_details.product.name"),
                        bind("category", "order_details.product.category.name"),
                        bind("quantity", "order_details.quantity"))
                // allows include=customer, include=details and include=details_product (the product of each line)
                .includables(
                        bind("customer"),
                        bind("details", "order_details"),
                        bind("details_product", "order_details.product"))
                .build();
    }
}
```

Le dépôt, le contrôleur et l'exécution sont ceux de [Démarrer avec jOOQ](/fr/start-jooq).

## Comment une relation est lue

Une relation demandée par `include` est une colonne de la requête, nommée comme la relation dans le chemin (`order_details`). Elle contient les lignes de la relation, remplies avec `multiset` de jOOQ ; une relation vers une seule ligne contient au plus une ligne. `Translator.of(query).columns()` ajoute ces colonnes : tu les lis dans la ligne que jOOQ rend, avec `row.get("order_details", Result.class)`.

`query.includes("customer")` dit si le client a demandé la relation, comme avec JPA : tu t'en sers pour ne lire une colonne que si elle est présente.

Sur MySQL, jOOQ envoie le `multiset` en plusieurs instructions SQL d'un coup : la connexion doit permettre `allowMultiQueries=true`. Sans cette option, une requête avec `include` échoue.

## Ce qui n'existe pas avec jOOQ

`@SQLRestriction`, `@SoftDelete` et `hibernateFilter` sont des fonctions d'Hibernate. Avec jOOQ, une condition fixe sur une relation s'écrit dans ta requête, après `Translator.of(query).filters()`.
