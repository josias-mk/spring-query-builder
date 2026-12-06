# Exécuter avec jOOQ : `columns()`, `filters()` et `orderBy()`

Cette page complète [Exécuter](/fr/execute) avec ce qui est propre à jOOQ : le code de la requête.

## Le code de cette page

jOOQ n'a pas de dépôt Spring Data avec `findAll`. Tu écris la requête dans une classe à toi, avec les trois pièces de `Translator.of(query)` :

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jooq.Translator;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;

class OrderRepository {

    private final DSLContext dsl;
    private final Table<Record> orders;

    OrderRepository(DSLContext dsl, Table<Record> orders) {
        this.dsl = dsl;
        this.orders = orders;
    }

    Result<Record> findAll(ParsedQuery<Record> query, int size) {
        Translator<Record> translator = Translator.of(query);
        // columns = what to read, with the relations asked by include; filters = filters of the URL; orderBy = sort of the URL
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }
}
```

- `columns()` : les colonnes à lire. Sans `selectables`, toutes celles de la table ; avec `selectables`, les colonnes déclarées, ou celles que `fields` choisit. Elle ajoute les relations demandées par `include` et les calculs.
- `filters()` : la condition de tous les filtres.
- `orderBy()` : le tri demandé, puis la clé primaire.

`.from(…)` reste à toi : une jointure à toi, un `limit`, un `offset`, un `fetchOne` se mettent comme dans n'importe quelle requête jOOQ.

## Ajouter une condition à toi

`filters()` est une `Condition` de jOOQ : tu y ajoutes la tienne avec `and`, dans une seconde méthode du même `OrderRepository`.

```java
package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jooq.Translator;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;

class OrderRepository {

    private final DSLContext dsl;
    private final Table<Record> orders;

    OrderRepository(DSLContext dsl, Table<Record> orders) {
        this.dsl = dsl;
        this.orders = orders;
    }

    Result<Record> findAll(ParsedQuery<Record> query, int size) {
        Translator<Record> translator = Translator.of(query);
        // columns = what to read, with the relations asked by include; filters = filters of the URL; orderBy = sort of the URL
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }

    Result<Record> findOpen(ParsedQuery<Record> query, int size) {
        Translator<Record> translator = Translator.of(query);
        // your own condition, added to the filters of the URL: the client cannot remove it
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters().and(orders.field("status", String.class).ne("CANCELLED")))
                .orderBy(translator.orderBy()).limit(size).fetch();
    }
}
```

Le client ne peut pas retirer ta condition : elle ne vient pas de l'URL.

## Une seule ligne, un compte

Pour une seule ligne, remplace `fetch()` par `fetchOne()` en ajoutant la condition de l'identifiant. Pour un compte, `dsl.fetchCount(orders, translator.filters())` compte les lignes sans les lire.

## Quand `include` charge

Une relation demandée par `include` est une colonne de la requête, remplie avec `multiset` : elle est lue avec la ligne, en un seul appel à la base (voir [Relations avec jOOQ](/fr/relations-jooq)).

## La page et sa taille

La bibliothèque ne lit pas la page : tu écris `limit` et `offset` toi-même, à partir des paramètres que ton API accepte.
