# Écrire ton propre filtre : `custom`

Certains filtres ne comparent pas un seul champ. Un client veut les commandes des clients de Lyon, en France, et il l'écrit en une seule valeur :

```
GET /orders?filter[place]=France:Lyon
```

`bind` ne sait pas couper `France:Lyon` en deux. Tu écris alors le filtre toi-même avec `custom(nom, …)`. L'API rend les commandes 7, 8 et 9.

Le texte de l'URL passe par trois étapes, et tu peux écrire chacune :

```
filter[place]=France:Lyon
   │ 1. convertir   le texte devient une valeur      Place("France", "Lyon")
   │ 2. valider     la valeur est-elle acceptée ?     sinon une erreur 422
   ▼ 3. condition   ce qu'il faut garder              une condition (Specification avec JPA, Condition avec jOOQ)
```

## Un filtre en une ligne : une fonction

Le plus court est une fonction qui reçoit la valeur, déjà convertie, et rend la condition. Le type de la valeur s'écrit dans la fonction : `(LocalDate date) -> …`. La bibliothèque lit ce type et convertit le texte de l'URL avant d'appeler la fonction.

- `filter[ordered_from]=2026-07-01` rend les commandes du 1ᵉʳ juillet 2026 ou après : 11 et 12. La condition compare le champ `orderDate` à la date.
- `filter[shipped]=true` rend les 8 commandes expédiées, `filter[shipped]=false` les 4 autres. Le texte est converti en `Boolean`, et la fonction choisit la condition.

La conversion suit les mêmes règles que pour un champ (voir [les types de valeur](/fr/filters#les-types-de-valeur)). `filter[ordered_from]=yesterday` répond par une erreur 422 : `unreadable value: yesterday`.

Si tu n'écris pas le type, `value -> …`, la bibliothèque ne sait pas en quoi convertir. C'est une [erreur dans `urlQuery()`](/fr/declare#ce-qui-est-verifie-au-demarrage) : `filter shipped: the type of the value is unknown: write it in the lambda, (LocalDate date) -> …, or give convert(…)`.

Un filtre à toi n'a pas de comparaison entre crochets : `filter[ordered_from][gt]=2026-07-01` est refusé par une erreur 400. Il attend une seule valeur : `filter[ordered_from]` répété est refusé par une erreur 422, `expected one value`.

## Convertir toi-même : `convert`

`.convert(…)` remplace la conversion par la tienne. C'est utile quand le texte de l'URL ne se lit pas directement dans le type voulu.

Exemple : un navigateur envoie souvent une date avec `toISOString()`, qui écrit un instant en heure universelle : `2026-06-11T23:30:00Z`. À Paris, il est déjà 1 h 30 le 12 juin. Le filtre `ordered_from_instant` convertit l'instant en jour de Paris :

- `filter[ordered_from_instant]=2026-06-11T23:30:00Z` lit le 12 juin et rend les commandes 11 et 12. La commande 10, du 11 juin, n'est pas rendue.
- `filter[ordered_from_instant]=2026-06-11`, sans heure, ne se lit pas comme un instant : erreur 422, `unreadable value: 2026-06-11`.

## Valider toi-même : `validate`

`.validate(règle, message)` refuse une valeur qui ne respecte pas la règle, avec une erreur 422 et ton message. Le filtre `ordered_from_past` refuse une date dans le futur : `filter[ordered_from_past]=2999-01-01` répond `the date is in the future`.

Tu peux enchaîner plusieurs `validate`. Ils s'exécutent dans l'ordre, et le premier qui échoue donne son message.

## Le code, selon ton outil

La condition que ton filtre rend dépend de ton outil : une `Specification` avec JPA, une `Condition` avec jOOQ. Le code complet de ces filtres, un filtre écrit en classe, et ce qui est propre à chaque outil sont dans [Filtre à toi avec JPA](/fr/custom-filters-jpa) et [Filtre à toi avec jOOQ](/fr/custom-filters-jooq). Un filtre écrit pour JPA ne compile pas dans une déclaration jOOQ, et l'inverse non plus.

