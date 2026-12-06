# Relations : `includables`

Une commande a un client et plusieurs lignes. Par défaut, l'API ne les charge pas : ce serait une requête SQL de plus pour chaque commande, même quand le client de l'API n'en a pas besoin. Le client de l'API demande ce qu'il veut voir avec le paramètre `include`.

Un client veut deux commandes, avec le nom de leur client. Il écrit :

```
GET /orders?include=customer&size=2
```

L'API répond, pour la partie `content` :

```json
[
  {"id": 1, "customer": "Alfreds Futterkiste", "details": null},
  {"id": 2, "customer": "Alfreds Futterkiste", "details": null}
]
```

Sans `include=customer`, le champ `customer` vaut `null`.

Cette page explique ce que le client écrit et ce qu'il reçoit : c'est pareil avec JPA et avec jOOQ. Le code complet de la déclaration et ce qui est propre à ton outil sont dans [Relations avec JPA](/fr/relations-jpa) et [Relations avec jOOQ](/fr/relations-jooq).

## Charger une relation : `bind`

`bind("customer")` permet `include=customer`. Le nom désigne la relation `customer` de la commande. Comme pour un filtre, un second argument donne un chemin différent du nom.

Le client peut demander plusieurs relations, séparées par une virgule : `include=customer,details_product`.

Un nom qui n'est pas dans `includables` donne une erreur 400. `include=media` répond :

```json
{"detail":"undeclared parameter: include=media; allowed: customer, details, details_product","instance":"/orders","status":400,"title":"Bad Request","parameter":"include=media"}
```

## Une relation multiple

`bind("details")` permet `include=details` : chaque commande arrive avec toutes ses lignes. `GET /orders?include=details&size=2` rend :

```json
[
  {"id": 1, "customer": null, "details": [{"quantity": 12, "product": null}, {"quantity": 2, "product": null}]},
  {"id": 2, "customer": null, "details": [{"quantity": 1, "product": null}, {"quantity": 10, "product": null}, {"quantity": 20, "product": null}]}
]
```

La page compte toujours en commandes, pas en lignes : `size=2` rend deux commandes, même si elles ont cinq lignes à elles deux. La page suivante (`&page=1`) rend les commandes 3 et 4.

Les lignes d'une commande arrivent sans ordre garanti.

## Une relation d'une relation

Le produit est une relation de la ligne, qui est une relation de la commande. `bind("details_product", "details.product")` charge les lignes et le produit de chaque ligne :

```json
[
  {"id": 1, "customer": null, "details": [{"quantity": 2, "product": "Ikura"}, {"quantity": 12, "product": "Chai"}]},
  {"id": 2, "customer": null, "details": [{"quantity": 20, "product": "Konbu"}, {"quantity": 10, "product": "Chang"}, {"quantity": 1, "product": "Carnarvon Tigers"}]}
]
```

Le client écrit le nom déclaré, jamais le chemin : `include=details.product` est refusé par une erreur 400.

## Filtrer à travers une relation multiple

Un filtre peut comparer un champ d'une relation multiple : `bind("product", "details.product.name")` compare le produit des lignes de chaque commande. Une commande a plusieurs lignes, donc le client dit combien de lignes doivent vérifier la comparaison, entre crochets juste après le nom :

- `[some]` : au moins une ligne. `filter[product][some]=Chai` rend les commandes 1, 4, 7 et 11.
- `[none]` : aucune ligne. `filter[product][none]=Chai` rend les commandes sans Chai : 2, 3, 5, 6, 8, 9, 10 et 12.
- `[every]` : toutes les lignes. `filter[quantity][every][gt]=5` rend les commandes dont chaque ligne a plus de 5 articles : 7 et 10.

Le mot est obligatoire : `filter[product]=Chai` répond par une erreur 400 avec le message `undeclared parameter: filter[product]; allowed: every, none, some`. Sur un champ qui ne traverse pas de relation multiple, ces mots sont refusés par une erreur 400.

Le client ne choisit ce mot que sur un filtre `bind` où il choisit aussi la comparaison. Un filtre dont ton code fixe le sens garde toujours « au moins une ligne » à travers une relation multiple, et le client n'écrit aucun mot :

- une comparaison fixe : avec `bind("tag_like", "tags").compare(CONTAINS)`, `filter[tag_like]=SAL` rend les produits qui ont au moins une étiquette contenant « sal » : 4 et 6 ;
- `anyMatch` et `allMatch` ;
- un filtre à toi (`custom(…)`) qui compare un champ d'une relation multiple. S'il rend sa propre `Specification`, c'est elle qui décide.

Ils se combinent avec toutes les comparaisons : `filter[product][none][contains]=Cha` rend les commandes sans Chai ni Chang : 3, 5, 8, 10 et 12. `filter[product][some][ne]=Chai` veut dire « au moins une ligne qui n'est pas Chai » : il rend aussi la commande 1, qui a une ligne Ikura. Pour « sans Chai », écris `[none]`.

Une commande sans aucune ligne passe `[none]` et `[every]` : elle n'a aucune ligne qui contredit la comparaison. Elle ne passe jamais `[some]`.

Quand plusieurs filtres `[some]` passent par la même relation multiple, ils doivent être vrais sur la même ligne :

- `filter[product][some]=Chai&filter[category][some]=Seafood` ne rend rien. Chai est une boisson, pas un produit de la mer. La commande 1 a bien une ligne Chai et une ligne Ikura, qui est un produit de la mer, mais ce sont deux lignes différentes.
- `filter[quantity][some][gt]=5&filter[quantity][some][lt]=10` rend les commandes 4, 5 et 7 : chacune a une ligne dont la quantité est entre 6 et 9. La commande 2 n'est pas rendue : elle a une ligne de 20 et une ligne de 1, mais aucune entre les deux.

Sur une collection d'éléments, comme les étiquettes d'un produit (`bind("tag", "tags")`), la règle est la même : `filter[tag][some]=fish` rend les produits 4, 5 et 7. Mais `[null]` y est refusé par une erreur 400 : une étiquette n'est jamais vide, Hibernate ignore une valeur vide dans une collection d'éléments.

Une `Map` est une relation multiple comme les autres : ses valeurs sont les lignes. Avec `Map<String, Item> items` et `@MapKey`, `bind("item", "items.name")` se filtre avec `[some]`, `[none]` ou `[every]`, et `bind("items")` se charge avec `include`.

Un filtre ne réduit pas les lignes chargées. `filter[product][some]=Chai&include=details_product` rend les quatre commandes qui ont une ligne Chai, chacune avec toutes ses lignes :

```json
[
  {"id": 1, "customer": null, "details": [{"quantity": 2, "product": "Ikura"}, {"quantity": 12, "product": "Chai"}]},
  {"id": 4, "customer": null, "details": [{"quantity": 6, "product": "Soy Sauce"}, {"quantity": 3, "product": "Chai"}]},
  {"id": 7, "customer": null, "details": [{"quantity": 24, "product": "Chai"}, {"quantity": 8, "product": "Aniseed Syrup"}]},
  {"id": 11, "customer": null, "details": [{"quantity": 5, "product": "Chai"}, {"quantity": 2, "product": "Aniseed Syrup"}]}
]
```

