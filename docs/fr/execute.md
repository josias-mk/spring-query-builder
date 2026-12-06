# Exécuter : ce que la bibliothèque te donne

La bibliothèque ne lit pas la base de données. Elle lit l'URL et te donne les pièces dont ton outil a besoin pour écrire la requête. C'est toi qui l'exécutes.

## Les pièces

`Translator.of(query)`, importé du module de ton outil, rend :

- **la condition** : `filters()`. Elle contient les filtres de l'URL. Avec JPA, c'est une `Specification` de Spring Data, et elle contient aussi le chargement des relations demandées par `include`. Avec jOOQ, c'est une `Condition` de jOOQ ;
- **l'ordre** : `sort()` avec JPA (un `Sort` de Spring Data), `orderBy()` avec jOOQ. C'est l'ordre de `sort`, puis la clé primaire, pour qu'une ligne ne passe jamais sur deux pages ;
- **les colonnes** : `columns()` avec jOOQ seulement. Avec JPA, `selections(root)` sert aux requêtes de colonnes (voir [Colonnes avec JPA](/fr/columns-jpa)).

## Ajouter ta propre condition

La condition de l'URL n'est qu'une pièce de ta requête. Tu peux y ajouter la tienne : `filters().and(…)`. Une route peut ainsi imposer sa condition en plus de celle du client, par exemple ne jamais montrer les commandes annulées. Le client ne peut pas retirer ta condition : elle ne vient pas de l'URL.

## La page et sa taille

La bibliothèque ne lit pas la page ni sa taille. Avec JPA, c'est Spring Data qui les lit (`Pageable`). Avec jOOQ, tu écris toi-même `limit` et `offset`.

## Le code, selon ton outil

- [Exécuter avec JPA](/fr/execute-jpa) : `findAll`, `findOne`, `findBy`, ajouter une condition, et quand `include` charge.
- [Exécuter avec jOOQ](/fr/execute-jooq) : `select`, `from`, `where`, `orderBy`, `limit`.

## Voir aussi

- Lire seulement certaines colonnes : [Colonnes](/fr/columns).
- Une somme ou un regroupement : [Sommes et regroupements](/fr/totals).
