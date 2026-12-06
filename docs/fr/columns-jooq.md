# Colonnes avec jOOQ

Cette page complète [Colonnes](/fr/columns) avec ce qui est propre à jOOQ : il n'y a pas de route à part, et ce qui compte comme colonne est plus simple.

## Pas de route à part

Avec JPA, `findAll` rend des entités entières : il faut une requête à toi pour lire seulement certaines colonnes. Avec jOOQ, tu écris toujours la requête, et `Translator.of(query).columns()` rend déjà les colonnes à lire :

- sans `selectables`, toutes les colonnes de la table ;
- avec `selectables`, les colonnes déclarées ;
- avec `fields`, seulement celles que le client choisit parmi les colonnes déclarées, nommées comme dans l'URL ;
- plus les relations demandées par `include` et les calculs (voir [Relations avec jOOQ](/fr/relations-jooq) et [Calculs avec jOOQ](/fr/computations-jooq)).

La même méthode du dépôt sert donc la route `/orders` et une route de colonnes :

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
        // columns = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }
}
```

Avec `fields=id,status`, la ligne rendue n'a que les colonnes `id` et `status`.

## Ce qui compte comme colonne

jOOQ voit les colonnes de la table : un champ est une colonne, quel que soit son type. Il n'y a pas d'objet intégré : une adresse rangée dans la ligne est simplement les colonnes `country`, `city`… de la table, et `bind("country")` suffit. Une relation et un chemin à travers une relation ne peuvent pas être dans `selectables`, comme avec JPA.

## Le total pour une page

`findAll` ne rend pas le nombre total de lignes. Si ton API doit le donner, ajoute à `OrderRepository` une seconde méthode qui compte les lignes avec la même condition, `translator.filters()` :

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
        // columns = what to read: the columns chosen with fields, and what include asks for
        return dsl.select(translator.columns()).from(orders)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }

    int total(ParsedQuery<Record> query) {
        // the number of rows that pass the filters of the URL
        return dsl.fetchCount(orders, Translator.of(query).filters());
    }
}
```
