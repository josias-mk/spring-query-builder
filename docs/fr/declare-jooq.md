# Déclaration avec jOOQ

Ce qui ne dépend pas de l'outil est dans [Déclaration](/fr/declare).

## Le code de cette page

La déclaration part d'une table jOOQ : `QueryDeclaration.of(Jooq.model(table))`. Elle a les parties décrites dans [Déclaration](/fr/declare) : `filterables`, `sortables`, `includables`, `selectables`, et les mêmes réglages.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jooq.Jooq.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderQueries {

    static QueryDeclaration<Record, Query<Record>> orders(Table<Record> orders) {
        // the paths follow the columns and foreign keys of the table orders
        return QueryDeclaration.of(Jooq.model(orders))
                // allows filter[status], filter[country] (through the customer) and filter[product] (through the lines and their product)
                .filterables(
                        bind("status"),
                        bind("country", "customer.country"),
                        bind("product", "order_details.product.name"))
                // allows sort=order_date and sort=company (the company name of the customer)
                .sortables(
                        bind("order_date"),
                        bind("company", "customer.company_name"))
                // allows include=details (the lines of the order) and include=details_count (their number)
                .includables(
                        bind("details", "order_details"),
                        includable.count("details_count", "order_details"))
                // the sort when the URL has none: the newest first
                .defaultSort("-order_date")
                .build();
    }
}
```

La table peut venir du générateur de code de jOOQ ou de `DSLContext.meta()`. Les chemins s'appuient sur les colonnes et les clés étrangères de la table. Pour trouver les tables qui pointent vers elle, il faut le schéma ; sans schéma, donne-les : `Jooq.model(table, tables)`.

## Écrire un chemin

Un chemin part de la table déclarée :

- une colonne s'écrit par son nom : `company_name`, ou `companyName` ;
- une relation vers une seule ligne s'écrit par le nom de sa colonne de clé étrangère sans `_id` : la colonne `customer_id` de `orders` donne `customer` ;
- une relation vers plusieurs lignes s'écrit par le nom de la table qui pointe vers celle-ci : depuis `orders`, `order_details`.

`order_details.product.name` part d'une commande, passe par ses lignes, puis par le produit de chaque ligne. Une table de liaison se traverse comme les autres : `customer_customer_demo.customer_type.id`.

Une relation vers une seule ligne dont la clé étrangère a plusieurs colonnes n'est pas reconnue : le chemin est refusé au démarrage. Un chemin qui n'existe pas est refusé de la même façon, avec un message qui nomme la table et le nom introuvable.

## Une déclaration nommée

Une déclaration n'a pas besoin de nom : elle prend le nom de sa table. Un nom sert à deux déclarations de la même table, comme avec JPA : `@Declaration("staff")` sur la méthode, et le même nom sur le paramètre du contrôleur.

```java
package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jooq.Query;
import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.jooq.Jooq;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Table;

class OrderRepository {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderRepository(DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration
    QueryDeclaration<Record, Query<Record>> declaration() {
        return QueryDeclaration.of(Jooq.model(orders))
                // allows filter[status]=SHIPPED and filter[country]=France
                .filterables(bind("status"), bind("country", "customer.country"))
                // allows sort=order_date and sort=-order_date
                .sortables(bind("order_date"))
                // allows include=customer
                .includables(bind("customer"))
                .build();
    }
}
```

Le dépôt est une classe à toi, pas une interface : `declaration()` n'a donc pas de `default`. La méthode peut être dans n'importe quel bean de l'application. Le contrôleur est dans [Démarrer avec jOOQ](/fr/start-jooq).

## Ce qui n'existe pas avec jOOQ

- Pas de vérification contre le modèle de JPA : jOOQ lit directement la table, et un chemin faux est refusé à la construction de la déclaration.
- Pas de dépôt Spring Data : `declaration()` est une méthode de ta classe.
