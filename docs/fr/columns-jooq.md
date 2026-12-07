# Colonnes avec jOOQ

Avec jOOQ, tu lis les colonnes avec la requête ordinaire : il n'y a pas de route à part. Ce que le client écrit dans `fields` est expliqué dans [Colonnes](/fr/columns).

## Pas de route à part

Avec jOOQ, tu écris toujours la requête, et `query.selects()` rend déjà les colonnes à lire :

- sans `selectables`, toutes les colonnes de la table ;
- avec `selectables`, les colonnes déclarées ;
- avec `fields`, seulement celles que le client choisit parmi les colonnes déclarées, nommées comme dans l'URL ;
- plus les relations demandées par `include` et les calculs (voir [Relations avec jOOQ](/fr/relations-jooq) et [Calculs avec jOOQ](/fr/computations-jooq)).

La même méthode du dépôt sert donc la route `/orders` et une route de colonnes :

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
        // selects = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }
}
```

Avec `fields=id,status`, la ligne rendue n'a que les colonnes `id` et `status`.

## Ce qui compte comme colonne

jOOQ voit les colonnes de la table : un champ est une colonne, quel que soit son type. Il n'y a pas d'objet intégré : une adresse rangée dans la ligne est simplement les colonnes `country`, `city`… de la table, et `bind("country")` suffit. Une relation et un chemin à travers une relation ne peuvent pas être dans `selectables`.

## Le total pour une page

`findAll` ne rend pas le nombre total de lignes. Si ton API doit le donner, ajoute à `OrderRepository` une seconde méthode qui compte les lignes avec la même condition, `query.filters()` :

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
        // selects = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(query.selects()).from(orders)
                .where(query.filters()).orderBy(query.orders()).limit(size).fetch();
    }

    int total(Query<Record> query) {
        // the number of rows that pass the filters of the URL
        return dsl.fetchCount(orders, query.filters());
    }
}
```
