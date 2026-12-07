# Exécuter avec jOOQ : `selects()`, `filters()` et `orders()`

Ce que la bibliothèque te donne est expliqué dans [Exécuter la requête](/fr/execute).

## Le code de cette page

jOOQ n'a pas de dépôt Spring Data avec `findAll`. Tu écris la requête dans une classe à toi, avec les trois pièces de `query`, qui est le `Query` du module jOOQ : `query.selects()`, `query.filters()` et `query.orders()` :

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jooq.Query;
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

    Result<Record> findAll(Query<Record> query, int size) {
        // selects = what to read, with the relations asked by include; filters = filters of the URL; orders = sort of the URL
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }
}
```

- `selects()` : les colonnes à lire. Sans `selectables`, toutes celles de la table ; avec `selectables`, les colonnes déclarées, ou celles que `fields` choisit. Elle ajoute les relations demandées par `include` et les calculs.
- `filters()` : la condition de tous les filtres.
- `orders()` : le tri demandé, puis la clé primaire.

`.from(…)` reste à toi : une jointure à toi, un `limit`, un `offset`, un `fetchOne` se mettent comme dans n'importe quelle requête jOOQ. Si tu préfères poser les trois pièces d'un coup, `query.applyOn(dsl.selectQuery(orders))` ajoute le `select`, le `where` et l'`order by` à la requête que `selectQuery(orders)` a déjà reliée à la table.

## Ajouter une condition à toi

`filters()` est une `Condition` de jOOQ : tu y ajoutes la tienne avec `and`, dans une seconde méthode du même `OrderRepository`.

```java
package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jooq.Query;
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

    Result<Record> findAll(Query<Record> query, int size) {
        // selects = what to read, with the relations asked by include; filters = filters of the URL; orders = sort of the URL
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }

    Result<Record> findOpen(Query<Record> query, int size) {
                // your own condition, added to the filters of the URL: the client cannot remove it
        return dsl.select(query.selects()).from(orders)
                .where(query.filters().and(orders.field("status", String.class).ne("CANCELLED")))
                .orderBy(query.orders()).limit(size).fetch();
    }
}
```

Le client ne peut pas retirer ta condition : elle ne vient pas de l'URL.

## Une seule ligne, un compte

Pour une seule ligne, remplace `fetch()` par `fetchOne()` en ajoutant la condition de l'identifiant. Pour un compte, `dsl.fetchCount(orders, query.filters())` compte les lignes sans les lire.

## Quand `include` charge

Une relation demandée par `include` est une colonne de la requête, remplie avec `multiset` : elle est lue avec la ligne, en un seul appel à la base (voir [Relations avec jOOQ](/fr/relations-jooq)).

## La page et sa taille

La page ne passe pas par la bibliothèque : avec jOOQ, tu écris `limit` et `offset` toi-même, à partir des paramètres que ton API accepte.
