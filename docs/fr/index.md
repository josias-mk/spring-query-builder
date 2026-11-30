# Ce que fait la bibliothèque

Spring Query Builder lit dans l'URL ce que le client demande (`?filter[status]=SHIPPED&include=customer&sort=-order_date`), refuse ce qui n'est pas déclaré, vérifie les valeurs, et rend des objets standard de Spring Data. Elle n'exécute aucune requête : Spring Data le fait.

```
GET /orders?filter[status]=SHIPPED&include=customer&sort=-order_date&paginate=15
  │
  ▼ JpaParsedQuery<Order> query         Spring Query Builder : lit et vérifie
  │                                     filter[debtor] → 400 · filter[ordered_from]=hier → 422
  │    .where()     → Specification     les filtres, et les relations demandées
  │    .sort()      → Sort              l'ordre
  ▼
orders.findAll(where, pageRequest)      Spring Data, sans rien de plus
  ▼
Page<Order>
```

Dans Spring MVC, le contrôleur reçoit `query` comme argument ([Spring MVC](/fr/spring-mvc)) ; ailleurs, `urlQuery.read(params)` donne le même objet.

La page et sa taille ne sont pas lues par la bibliothèque : Spring Data les lit déjà dans l'URL, avec des noms que tu règles (voir [Exécuter avec Spring Data](/fr/execute)).

Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7) et Java 17 sont requis.

## Sources

- [Spring Data JPA, Specifications et l'API fluide](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html)
- [Spring Data, fragments et la classe de base d'un dépôt](https://docs.spring.io/spring-data/commons/reference/repositories/custom-implementations.html)
- [Spring Data Commons, chemins de propriétés](https://docs.spring.io/spring-data/commons/reference/property-paths.html)
