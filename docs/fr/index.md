# Ce que fait la bibliothèque

Ton API rend des commandes. Ses clients veulent choisir ce qu'ils reçoivent : seulement certaines commandes, dans un certain ordre, avec certaines informations en plus. Ils l'écrivent dans l'URL :

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
```

Spring Query Builder lit cette URL pour toi :

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
  │
  ▼ la bibliothèque lit l'URL et la compare à ta déclaration urlQuery()
  │    un nom absent de la déclaration   → erreur 400, ta méthode n'est pas appelée
  │    une valeur illisible              → erreur 422
  │    sinon : la condition = les commandes des clients français, avec leur client
  │            l'ordre       = de la plus récente à la plus ancienne
  ▼ ton outil exécute (Spring Data JPA ou jOOQ)
  │    JPA  : orders.findAll(condition, ordre)
  │    jOOQ : dsl.select(colonnes).from(orders).where(condition).orderBy(ordre)
  ▼
les commandes 12, 9, 8, 7, 4 et 3, chacune avec son client
```

La bibliothèque n'écrit et n'exécute aucune requête SQL. Elle te rend des objets standard de ton outil : une `Specification` et un `Sort` de Spring Data avec JPA, une `Condition` et des champs de tri de jOOQ avec jOOQ. Ta requête fait le reste, comme d'habitude.

## Ce que le client peut demander

- **Filtrer** : `filter[status]=SHIPPED`, `filter[freight][gt]=30`. Voir [Filtres](/fr/filters).
- **Trier** : `sort=-order_date,freight`. Voir [Tris](/fr/sorts).
- **Charger des relations** : `include=customer`. Voir [Relations](/fr/relations).
- **Choisir les colonnes** : `fields=id,status`. Voir [Colonnes](/fr/columns).
- **Ajouter des calculs** : `include=details_count`. Voir [Calculs](/fr/computations).

Le client ne peut demander que ce que tu as permis, dans `urlQuery()`. La page et sa taille ne sont pas lues par la bibliothèque : Spring Data les lit avec JPA, ton code les lit avec jOOQ.

## Par où commencer

[Démarrer en six étapes](/fr/start) va d'une application Spring Boot à la première réponse, avec Spring Data JPA ([Démarrer avec JPA](/fr/start-jpa)) ou avec jOOQ ([Démarrer avec jOOQ](/fr/start-jooq)).

Chaque page de la doc explique d'abord le concept, pour tout le monde. Quand ton outil a quelque chose de propre, la page a deux pages filles dans le menu : « Avec JPA » et « Avec jOOQ ».

## Versions

Écrite et testée avec Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7), sur Java 17 ou plus. Le module jOOQ (jOOQ 3.21) demande Java 21 ou plus. Les tests tournent sur PostgreSQL et MySQL.

## Sources

- [Spring Data JPA, Specifications](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html)
- [Spring Data, ajouter une méthode à un dépôt](https://docs.spring.io/spring-data/commons/reference/repositories/custom-implementations.html)
- [Spring Data Commons, chemins de propriétés](https://docs.spring.io/spring-data/commons/reference/property-paths.html)
