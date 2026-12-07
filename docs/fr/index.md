# Ce que fait la bibliothèque

Prenons une boutique en ligne dont l'API rend des commandes. Les clients de cette API veulent choisir ce qu'ils reçoivent : seulement certaines commandes, dans un certain ordre, avec certaines informations en plus. Ils l'écrivent dans l'URL :

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
```

Avec Spring Query Builder, tu déclares une fois ce que l'URL a le droit de demander. À chaque appel, la bibliothèque lit l'URL du client :

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
  │
  ▼ la bibliothèque compare l'URL à ta déclaration declaration()
  │    un nom absent de la déclaration   → erreur 400, ta méthode n'est pas appelée
  │    une valeur illisible              → erreur 422
  │    sinon : la condition = les commandes des clients français, avec leur client
  │            l'ordre       = de la plus récente à la plus ancienne
  ▼ toi, tu exécutes la requête (Spring Data JPA ou jOOQ)
  │    JPA  : orders.findAll(condition, ordre)
  │    jOOQ : dsl.select(colonnes).from(orders).where(condition).orderBy(ordre)
  ▼
les commandes 12, 9, 8, 7, 4 et 3, chacune avec son client
```

Tu écris et tu exécutes la requête comme d'habitude : la bibliothèque n'écrit ni n'exécute de SQL. Elle te donne les pièces, dans le paramètre `query` de ton contrôleur : avec JPA, une `Specification` de Spring Data (la condition, la jointure des relations vers une seule entité et l'ordre) ; avec jOOQ, une `Condition`, des champs de tri et des colonnes.

## Ce que le client peut demander

- **Filtrer** : `filter[status]=SHIPPED`, `filter[freight][gt]=30`. Voir [Filtres](/fr/filters).
- **Trier** : `sort=-order_date,freight`. Voir [Tris](/fr/sorts).
- **Charger des relations** : `include=customer`. Voir [Relations](/fr/relations).
- **Choisir les colonnes** : `fields=id,status`. Voir [Colonnes](/fr/columns).
- **Ajouter des calculs** : `include=details_count`. Voir [Calculs](/fr/computations).

Le client ne peut demander que ce que tu as permis dans `declaration()`. La page et sa taille (`page`, `size`) ne passent pas par la bibliothèque : Spring Data les lit avec JPA, et ton code les lit avec jOOQ.

## Par où commencer

[Pas à pas](/fr/start) va d'une application Spring Boot à la première réponse, avec Spring Data JPA ([Démarrer avec JPA](/fr/start-jpa)) ou avec jOOQ ([Démarrer avec jOOQ](/fr/start-jooq)).

Chaque page explique l'idée, qui est la même avec JPA et avec jOOQ. Quand le code diffère, la page a deux pages filles dans le menu : « Avec JPA » et « Avec jOOQ ».

## Versions

Écrite et testée avec Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7), sur Java 17 ou plus. Le module jOOQ (jOOQ 3.21) demande Java 21 ou plus. Les tests tournent sur PostgreSQL et MySQL.

## Sources

- [Spring Data JPA, Specifications](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html)
- [Spring Data, ajouter une méthode à un dépôt](https://docs.spring.io/spring-data/commons/reference/repositories/custom-implementations.html)
- [Spring Data Commons, chemins de propriétés](https://docs.spring.io/spring-data/commons/reference/property-paths.html)
