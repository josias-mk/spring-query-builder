# Démarrer

Cette page part d'une application Spring Boot et va jusqu'à la première réponse. Elle suit l'exemple Northwind du dépôt GitHub : une boutique, ses clients et leurs commandes. Le parcours est le même avec Spring Data JPA et avec jOOQ ; le code dépend de ton outil.

## Le besoin

Ton API a une route `GET /orders` qui rend les commandes. Un client de ton API veut les commandes des clients français, de la plus récente à la plus ancienne, avec le nom du client de chaque commande. Il l'écrit dans l'URL :

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
```

- `filter[country]=France` garde seulement les commandes des clients français.
- `sort=-order_date` trie par date de commande. Le signe moins met la plus récente en premier.
- `include=customer` charge le client de chaque commande.

Tu écris une seule fois la déclaration de ce que l'URL a le droit de demander. À chaque appel, la bibliothèque lit l'URL, refuse ce qui n'est pas dans ta déclaration, et te rend la condition et l'ordre sous la forme d'objets de ton outil : une `Specification` et un `Sort` de Spring Data avec JPA, une `Condition` et des champs de tri de jOOQ avec jOOQ. Tu les donnes à ta requête, qui s'exécute comme d'habitude : un dépôt Spring Data (ton interface `JpaRepository`) avec JPA, `dsl.select(…)` avec jOOQ.

Il faut six étapes, les mêmes avec les deux outils :

1. **Ajouter la dépendance** : un ou deux modules, selon ton outil.
2. **Activer la bibliothèque** : une annotation sur la classe de ton application.
3. **Écrire ce que l'URL a le droit de demander** : la déclaration, avec `UrlQuery.of(…)` et `bind(…)`.
4. **Recevoir l'URL lue dans le contrôleur** : un paramètre `ParsedQuery`.
5. **Choisir ce que l'API renvoie** : tu écris la requête avec les pièces que la bibliothèque te donne.
6. **Répondre quand l'URL est refusée** : une erreur 400 ou 422, avec un message.

Choisis le parcours de ton outil, avec son code complet, ses réponses réelles et ce qui lui est propre :

- [Démarrer avec JPA](/fr/start-jpa) : deux dépendances, `urlQuery()` en méthode `default` du dépôt Spring Data, `findAll` pour exécuter.
- [Démarrer avec jOOQ](/fr/start-jooq) : une dépendance, Java 21, une classe de dépôt à toi, `select` pour exécuter.

## Et ensuite

Chaque partie de la déclaration a sa page, qui montre tout ce que le client peut écrire :

- [Filtres](/fr/filters) : comparer (`filter[freight][gt]=30`), donner plusieurs valeurs, chercher dans plusieurs champs.
- [Écrire ton propre filtre](/fr/custom-filters) : un filtre qui ne compare pas un seul champ.
- [Tris](/fr/sorts) : trier sur plusieurs champs, un tri par défaut.
- [Relations](/fr/relations) : charger une relation multiple, une relation d'une relation, filtrer à travers une relation multiple.
- [Colonnes](/fr/columns) : lire seulement certaines colonnes avec `fields`.
- [Calculs](/fr/computations) : ajouter un nombre de lignes ou une somme avec `include`.
- [Erreurs 400 et 422](/fr/validate) : tous les cas de refus.

