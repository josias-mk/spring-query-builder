# Tris : `sortables`

Un tri choisit l'ordre des lignes. Le client l'écrit dans l'URL avec le paramètre `sort`.

Un client veut les commandes de la plus récente à la plus ancienne. Il écrit :

```
GET /orders?sort=-order_date
```

L'API rend les commandes 12, 11, 10, et ainsi de suite jusqu'à la commande 1, passée le 10 janvier 2026.

Cette page explique ce que le client écrit et ce qu'il reçoit : c'est pareil avec JPA et avec jOOQ. Le code complet de la déclaration est dans [Tris avec JPA](/fr/sorts-jpa) et [Tris avec jOOQ](/fr/sorts-jooq).

`bind` relie le nom de l'URL au champ, comme pour un filtre. `bind("order_date")` trie sur le champ `orderDate`. `bind("company", "customer.companyName")` trie sur le nom de la société du client de la commande : le client écrit `sort=company`.

Un nom qui n'est pas dans `sortables` donne une erreur 400. `sort=shipped_date` répond :

```json
{"detail":"undeclared parameter: sort=shipped_date; allowed: company, freight, id, order_date","instance":"/orders","status":400,"title":"Bad Request","parameter":"sort=shipped_date"}
```

## Écrire le tri dans l'URL

Sans signe, le tri est croissant : `sort=order_date` rend la commande la plus ancienne en premier. Le signe moins le rend décroissant : `sort=-order_date` rend la plus récente en premier.

Le client peut trier sur plusieurs champs, séparés par une virgule. Le deuxième champ départage les lignes qui ont la même valeur dans le premier. `sort=-company,-order_date` trie par nom de société, de Z à A, puis, pour une même société, de la commande la plus récente à la plus ancienne. Il rend 10, 6, 5, 12, 4, 3, 11, 2, 1, 9, 8, 7 : « Hanari Carnes » (10), puis les deux commandes de « Ernst Handel » (6, puis 5), et ainsi de suite.

Un nom écrit deux fois ne compte qu'une fois, dans le premier sens écrit : `sort=freight,-freight` trie comme `sort=freight`.

## Le tri par défaut : `defaultSort`

`defaultSort(…)` donne l'ordre à utiliser quand le client n'écrit pas `sort`, ou quand il l'écrit vide (`sort=`). Avec `defaultSort("-order_date")`, `GET /orders` rend les commandes de la plus récente à la plus ancienne, comme `sort=-order_date`.

Sans `defaultSort` et sans `sort` dans l'URL, les lignes sont triées par leur clé primaire (voir [Deux lignes à égalité](#deux-lignes-a-egalite)).

## Les lignes sans valeur

Une ligne sans valeur dans le champ trié vient toujours en dernier, que le tri soit croissant ou décroissant. La commande 6 n'a pas de frais de port : elle est la dernière avec `sort=freight` et aussi avec `sort=-freight`. La bibliothèque le demande à ton outil pour chaque tri : `nullsLast` de Spring Data avec JPA, `nullsLast()` de jOOQ avec jOOQ. Les tests de la bibliothèque le vérifient sur PostgreSQL et sur MySQL.

## Deux lignes à égalité

Quand deux lignes ont la même valeur dans le champ trié, la base de données ne garantit pas leur ordre. D'une page à la suivante, une ligne pourrait être montrée deux fois pendant qu'une autre ne serait jamais montrée.

La bibliothèque l'empêche : elle ajoute la clé primaire à la fin de chaque tri (avec JPA, le champ marqué `@Id` ou `@EmbeddedId` ; avec jOOQ, la clé primaire de la table), si le tri ne la contient pas déjà. `sort=company` devient `order by company, id`.

Exemple réel sur Northwind, avec PostgreSQL. « 100% Fruit_Market » a trois commandes : 7, 8 et 9. Le client les lit deux par deux, triées par société :

```
GET /orders?sort=company&size=2           →  commandes 7, 8
GET /orders?sort=company&size=2&page=1    →  commandes 9, 1
```

Chaque commande est sur une seule page.

## Un tri à travers une relation

Un tri peut passer par une relation vers une seule entité. `bind("company", "customer.companyName")` passe par le client de la commande.

Un tri ne peut pas passer par une relation multiple. Une commande a plusieurs lignes : `bind("quantity", "details.quantity")` n'a pas de sens, car il y a plusieurs quantités par commande. C'est une [erreur dans `urlQuery()`](/fr/filters#une-erreur-dans-urlquery), avec le message `a sort cannot go through a list`.

## Un tri à toi : `custom`

Quand l'ordre ne vient pas d'un seul champ, tu l'écris toi-même avec `custom(nom, …)`. Par exemple, trier les clients par la longueur du nom de leur société : `GET /customers?sort=name_length` rend `BONAP` (« Bon app' », 8 caractères), `ERNSH`, `HANAR`, `FRUIT`, puis `ALFKI` (« Alfreds Futterkiste », 19 caractères). `sort=-name_length` rend l'ordre inverse.

Un tri à toi prend sa place dans l'URL comme les autres : `sort=name_length,company_name` trie d'abord par longueur, puis par nom. Le code du tri dépend de ton outil : voir [Tris avec JPA](/fr/sorts-jpa#un-tri-a-toi-custom) et [Tris avec jOOQ](/fr/sorts-jooq#un-tri-a-toi-custom).

Deux tris avec le même nom sont une [erreur dans `urlQuery()`](/fr/filters#une-erreur-dans-urlquery), avec le message `sort declared twice: name_length`.
