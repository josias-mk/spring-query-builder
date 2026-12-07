# Exécuter : ce que la bibliothèque te donne

Tu écris et tu exécutes la requête. La bibliothèque, elle, lit l'URL et te donne les pièces dont ton outil a besoin : la condition, l'ordre et les colonnes.

## Les pièces

Le paramètre `query` de ton contrôleur est le `Query` du module de ton outil, JPA ou jOOQ. Il te donne les pièces :

- **la condition** : `query.specification()` avec JPA, `query.filters()` avec jOOQ. Elle contient les filtres de l'URL. Avec JPA, `query.specification()` est une `Specification` de Spring Data. En plus de la condition, `query.specification()` ajoute à la requête SQL le `ORDER BY` du paramètre `sort` et un `JOIN` pour chaque relation qui pointe vers une seule entité (une commande a un seul client), demandée par `include`. Elle ne joint pas les relations multiples comme `details` : la bibliothèque les charge juste après la page ([Relations avec JPA](/fr/relations-jpa)). Avec jOOQ, c'est une `Condition` de jOOQ ;
- **l'ordre** : avec JPA, il est déjà dans la `Specification` ; pour une requête Criteria à toi, `query.orders(root, cb)` le donne. Avec jOOQ, `query.orders()` rend les champs de tri de `sort`. Dans les deux cas, la clé primaire suit, pour qu'une ligne ne passe jamais sur deux pages ;
- **les colonnes** : `query.selects()` avec jOOQ. Avec JPA, `query.selects(root)` sert aux requêtes de colonnes (voir [Colonnes avec JPA](/fr/columns-jpa)).

## Tout poser d'un coup : `applyOn`

Quand tu as déjà la requête de ton outil, `applyOn` y pose les pièces :

- avec JPA, `query.applyOn(criteriaQuery, root, cb)` pose le `where` et l'`order by` sur ta requête Criteria, et le `select` quand l'URL a demandé `fields` ;
- avec jOOQ, `query.applyOn(dsl.selectQuery(orders))` pose le `select`, le `where` et l'`order by` ; le `from` reste à toi.

## Ajouter ta propre condition

La condition de l'URL n'est qu'une pièce de ta requête. Tu peux y ajouter la tienne : `query.specification().and(…)` avec JPA, `query.filters().and(…)` avec jOOQ. Une route peut ainsi imposer sa condition en plus de celle du client, par exemple ne jamais montrer les commandes annulées. Le client ne peut pas retirer ta condition : elle ne vient pas de l'URL.

## La page et sa taille

La page et sa taille ne passent pas par la bibliothèque. Avec JPA, c'est Spring Data qui les lit (`Pageable`). Avec jOOQ, tu écris toi-même `limit` et `offset`.

## Le code, selon ton outil

- [Exécuter avec JPA](/fr/execute-jpa) : `findAll`, `findOne`, `findBy`, ajouter une condition, et quand `include` charge.
- [Exécuter avec jOOQ](/fr/execute-jooq) : `select`, `from`, `where`, `orderBy`, `limit`.

## Voir aussi

- Lire seulement certaines colonnes : [Colonnes](/fr/columns).
- Une somme ou un regroupement : [Sommes et regroupements](/fr/totals).
