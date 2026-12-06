# Calculs d'une relation

Un calcul peut porter sur les éléments d'une relation au lieu de la ligne elle-même. Par exemple : pour chaque client, ses commandes, et pour chaque commande, son nombre de lignes.

Un client veut les deux premiers clients par nom de société, chacun avec ses commandes et le nombre de lignes de chaque commande. Il écrit :

```
GET /customers/with-orders?fields=id,company_name&include=orders,orders.details_count&sort=company_name&size=2
```

L'API répond :

```json
[
  {"id":"FRUIT","company_name":"100% Fruit_Market","orders":[{"id":7,"details_count":2},{"id":8,"details_count":2},{"id":9,"details_count":3}]},
  {"id":"ALFKI","company_name":"Alfreds Futterkiste","orders":[{"id":1,"details_count":2},{"id":2,"details_count":3},{"id":11,"details_count":2}]}
]
```

`orders.details_count` se lit « le calcul `details_count` de chaque élément de `orders` ».

Cette page explique ce que le client écrit et ce qu'il reçoit : c'est pareil avec JPA et avec jOOQ. Le code complet est dans [Calculs d'une relation avec JPA](/fr/computations-relations-jpa) et [Calculs d'une relation avec jOOQ](/fr/computations-relations-jooq). La déclaration se fait avec la seconde forme de `includables` : d'abord le nom de la relation, tel qu'il est déclaré dans `includables(bind(…))`, puis les calculs de chacun de ses éléments.

## Ce que le client peut écrire

- `include=orders,orders.details_count,orders.max_price` ajoute deux calculs à chaque commande. Pour le client `FRUIT`, la commande 7 a 2 lignes et un prix le plus haut de 18,00 ; la commande 8, 2 lignes et 81,00 ; la commande 9, 3 lignes et 62,50.
- `include=orders` seul rend les commandes avec leur seul `id` : `{"id":"FRUIT","orders":[{"id":7},{"id":8},{"id":9}]}`.
- `include=orders.details_count` sans `orders` est vérifié, puis ignoré : la réponse n'a pas de commandes. C'est la même règle que `fields[customer]` sans `include=customer` sur la page [Colonnes](/fr/columns).
- Un calcul inconnu donne une erreur 400 qui liste tous les noms permis : `include=orders.nope` répond `undeclared parameter: include=orders.nope; allowed: orders, orders.details_count, orders.max_price`.
- `include=details_count`, sans le nom de la relation devant, est aussi refusé : ce calcul n'existe que sous `orders`.

Un calcul de la ligne elle-même et un calcul d'une relation peuvent porter le même nom, car le nom de la relation les sépare dans l'URL.

## Ce qui est refusé dans `urlQuery()`

Ces fautes sont des [erreurs dans `urlQuery()`](/fr/filters#une-erreur-dans-urlquery) :

- des calculs sous une relation que `includables` ne déclare pas : `computations of an undeclared relation: orders` ;
- autre chose qu'un calcul sous une relation, par exemple `bind(…)` : `only computations can be declared under a relation: orders`.

La relation peut être une relation multiple, comme `orders`, ou une relation vers une seule entité.
