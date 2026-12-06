# Ce que l'URL peut demander avec jOOQ

Cette page complète [Ce que l'URL peut demander](/fr/declare) avec ce qui est propre à jOOQ : la table, les chemins, la déclaration nommée, et la lecture à la main.

## Le code de cette page

La déclaration part d'une table jOOQ : `UrlQuery.of(Jooq.model(table))`. Les mêmes parties existent qu'avec JPA : `filterables`, `sortables`, `includables`, `selectables`, et les mêmes réglages.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.Record;
import org.jooq.Table;

class OrderQueries {

    static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
        // the paths follow the columns and foreign keys of the table orders
        return UrlQuery.of(Jooq.model(orders))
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

La table peut venir du générateur de code de jOOQ ou de `DSLContext.meta()`. La bibliothèque lit ses colonnes et ses clés étrangères. Elle a besoin du schéma de la table pour trouver les tables qui pointent vers elle ; sans schéma, donne-les : `Jooq.model(table, tables)`.

## Écrire un chemin

Un chemin part de la table déclarée :

- une colonne s'écrit par son nom : `company_name`, ou `companyName` ;
- une relation vers une seule ligne s'écrit par le nom de sa colonne de clé étrangère sans `_id` : la colonne `customer_id` de `orders` donne `customer` ;
- une relation vers plusieurs lignes s'écrit par le nom de la table qui pointe vers celle-ci : depuis `orders`, `order_details`.

`order_details.product.name` part d'une commande, passe par ses lignes, puis par le produit de chaque ligne. Une table de liaison se traverse comme les autres : `customer_customer_demo.customer_type.id`.

Une relation vers une seule ligne dont la clé étrangère a plusieurs colonnes n'est pas reconnue : le chemin est refusé au démarrage. Un chemin qui n'existe pas est refusé de la même façon, avec un message qui nomme la table et le nom introuvable.

## Une déclaration nommée

Avec jOOQ, toutes les tables donnent le même type `Record` : donne un nom à chaque déclaration, avec `@Declaration("orders")` sur la méthode, et le même nom sur le paramètre du contrôleur.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Table;

class OrderRepository {

    private final Table<Record> orders;

    @SuppressWarnings("unchecked")
    OrderRepository(DSLContext dsl) {
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
    }

    @Declaration("orders")
    UrlQueryDeclaration<Record> urlQuery() {
        return UrlQuery.of(Jooq.model(orders))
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

Le dépôt est une classe à toi, pas une interface : `urlQuery()` n'a donc pas de `default`. La méthode peut être dans n'importe quel bean de l'application. Le contrôleur est dans [Démarrer avec jOOQ](/fr/start-jooq).

## Sans Spring MVC

Hors d'un contrôleur, tu lis les paramètres toi-même avec `read(…)`, qui prend un dictionnaire : chaque nom avec sa liste de valeurs.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jooq.Jooq;
import io.github.mkjosias.querybuilder.jooq.Translator;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;
import org.springframework.stereotype.Component;

@Component
class ShippedOrdersReport {

    private final DSLContext dsl;
    private final Table<Record> orders;
    private final UrlQueryDeclaration<Record> urlQuery;

    @SuppressWarnings("unchecked")
    ShippedOrdersReport(DSLContext dsl) {
        this.dsl = dsl;
        this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
        // built once: a declaration does not change
        this.urlQuery = UrlQuery.of(Jooq.model(orders))
                .filterables(bind("status"))
                .sortables(bind("order_date"))
                .build();
    }

    Result<Record> shipped() {
        // no HTTP request here: the parameters of the URL are written in code
        ParsedQuery<Record> query = urlQuery.read(Map.of(
                "filter[status]", List.of("SHIPPED"),
                "sort", List.of("-order_date")));
        Translator<Record> translator = Translator.of(query);
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(20).fetch();
    }
}
```

`read` vérifie et refuse exactement comme pour un appel HTTP : `filter[debtor]` n'est pas déclaré dans cette classe, donc `Map.of("filter[debtor]", List.of("1"))` serait refusé avec une erreur 400.

## Ce qui n'existe pas avec jOOQ

- Pas de vérification contre le modèle de JPA : jOOQ lit directement la table, et un chemin faux est refusé à la construction de la déclaration.
- Pas de dépôt Spring Data : `urlQuery()` est une méthode de ta classe.
