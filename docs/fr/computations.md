# Calculs : `includable.count` et les autres

Un calcul est une valeur que la base de données calcule pour chaque ligne : le nombre de lignes d'une commande, la somme de leurs quantités, le prix le plus haut. Le client le demande avec `include`, comme une relation.

Un client veut, pour les trois premières commandes, leur nombre de lignes et la quantité totale commandée. Il écrit :

```
GET /orders/columns?fields=id&include=details_count,quantity_total&sort=order_date&size=3
```

L'API répond :

```json
[{"id":1,"details_count":2,"quantity_total":14},{"id":2,"details_count":3,"quantity_total":31},{"id":3,"details_count":1,"quantity_total":5}]
```

La commande 1 a deux lignes : 12 Chai et 2 Ikura, soit 14 articles.

Cette page explique ce que le client écrit et ce qu'il reçoit : c'est pareil avec JPA et avec jOOQ. Le code complet, et ce qui est propre à ton outil, sont dans [Calculs avec JPA](/fr/computations-jpa) et [Calculs avec jOOQ](/fr/computations-jooq). Un calcul n'est pas un champ de la table : il se lit avec les colonnes que ton outil te donne (`Translator.of(query).columns()` avec jOOQ), pas avec `findAll` de Spring Data.

## Les calculs possibles

Chaque calcul prend deux arguments : le nom que le client écrit dans `include`, puis le chemin de ce qu'on calcule.

- `includable.count(nom, chemin)` compte. `includable.count("details_count", "details")` compte les lignes de chaque commande.
- `includable.sum(nom, chemin)` additionne. `includable.sum("quantity_total", "details.quantity")` additionne les quantités des lignes.
- `includable.avg(nom, chemin)` fait la moyenne.
- `includable.min(nom, chemin)` et `includable.max(nom, chemin)` donnent la plus petite et la plus grande valeur. `includable.max("max_price", "details.unitPrice")` donne le prix unitaire le plus haut : 31,00 pour la commande 1, 62,50 pour la commande 2.
- `includable.exists(nom, chemin)` dit s'il y a au moins un élément : `true` ou `false`.

Un nom qui n'est pas déclaré donne une erreur 400, avec la liste de tout ce que `include` accepte :

```json
{"detail":"undeclared parameter: include=nope; allowed: details, details_count, has_big_line, max_price, quantity_total, state","instance":"/orders/columns","status":400,"title":"Bad Request","parameter":"include=nope"}
```

Un calcul et une relation ne peuvent pas porter le même nom : c'est une [erreur dans `urlQuery()`](/fr/filters#une-erreur-dans-urlquery), avec le message `include declared twice: details`.

## Le chemin

Le chemin part de l'entité et passe par au moins une relation. Il peut passer par une relation multiple ou une relation vers une seule entité, à n'importe quelle profondeur. Par exemple, `includable.sum("quantity_total", "subordinates.orders.details.quantity")` sur un employé additionne les quantités des commandes de ses subordonnés.

Ce que le chemin doit atteindre dépend du calcul :

- `count` et `exists` finissent sur une relation (`details`) ou sur une collection d'éléments (`tags`).
- `sum` et `avg` finissent sur un nombre.
- `min` et `max` finissent sur un nombre, une date ou un texte : `includable.min("first_company", "customer.companyName")` est accepté.

Ces chemins sont des [erreurs dans `urlQuery()`](/fr/filters#une-erreur-dans-urlquery) :

- un champ de la commande elle-même, sans relation : `includable.max("last", "orderDate")` donne `max needs a path through a relation: orderDate` ;
- une somme sur une relation au lieu d'un champ : `sum needs an attribute, not a relation: details` ;
- une somme sur un texte : `sum needs a number: customer.companyName` ;
- un champ qui n'existe pas : `No property 'detials' found for type 'Order'` avec JPA, `No property 'nope' found for table 'orders'` avec jOOQ.

## Limiter, écrire, trier : le code de ton outil

- **Compter seulement certaines lignes** : `.where(condition)` limite le calcul aux éléments qui respectent la condition. `has_big_line` dit par exemple si la commande a au moins une ligne de 10 articles ou plus. La condition s'écrit avec ton outil.
- **Un calcul à toi** : pour une valeur qui n'est ni un compte ni une somme, tu écris l'expression toi-même avec `includable.custom(nom, …)`. `state` vaut par exemple `"open"` quand la commande n'a pas de date d'expédition.
- **Trier ou filtrer sur un calcul** : la bibliothèque ne le fait pas. C'est ta requête qui le fait, avec l'expression que ton outil rend pour le calcul.

Le code de ces trois cas est dans [Calculs avec JPA](/fr/computations-jpa) et [Calculs avec jOOQ](/fr/computations-jooq).

## Quand il n'y a rien à calculer

Quand une commande n'a aucune ligne, `count` vaut 0 et `exists` vaut `false`. `sum`, `avg`, `min` et `max` valent `null`, comme en SQL. Les tests de la bibliothèque le vérifient ; aucune commande de Northwind n'est sans ligne.

## Les calculs d'une relation

`include=orders.details_count` sur un client calcule le nombre de lignes de chaque commande du client, et non du client lui-même. Ce cas a sa propre page : [Calculs d'une relation](/fr/computations-relations).

