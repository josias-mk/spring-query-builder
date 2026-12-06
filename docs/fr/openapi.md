# Décrire l'API avec OpenAPI

Un document OpenAPI décrit les routes d'une API HTTP, leurs paramètres et leurs réponses. Avec Spring, `springdoc-openapi` le produit à partir des contrôleurs. Le module `query-builder-openapi` lui dit quels paramètres d'URL ta déclaration permet.

## Pourquoi un module

Sans lui, `springdoc` ne connaît pas `ParsedQuery`. Pour la route `GET /orders` de Northwind, il décrit un paramètre `query` obligatoire dont le schéma est `ParsedQueryOrder`, le type interne de la bibliothèque (avec ses `Comparison`, `Operator`, `And`…). Il ne décrit aucun `filter[…]`, aucun `sort`, aucun `include`. La documentation de l'API dit alors le contraire de ce que le client écrit dans l'URL.

Avec le module, ce paramètre disparaît du document, et chaque route décrit ce que sa déclaration `urlQuery()` permet. Tu ne l'écris pas deux fois.

## Ajouter la dépendance

::: warning
La version 0.1.0 n'est pas encore publiée sur Maven Central.
:::

Avec Gradle :

```kotlin
dependencies {
    implementation("io.github.josias-mk:query-builder-openapi:0.1.0")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-api:3.1.1")
}
```

Avec Maven :

```xml
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-openapi</artifactId>
    <version>0.1.0</version>
</dependency>
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-api</artifactId>
    <version>3.1.1</version>
</dependency>
```

`springdoc-openapi` 3.1 est la version testée avec Spring Boot 4.1. Le module s'active seul quand `springdoc` est dans l'application et que `@EnableUrlQuerySupport` est posé ([Démarrer](/fr/start-jpa#_2-activer-la-bibliotheque)). Il n'y a rien d'autre à écrire.

## Ce que le document contient

Pour la route `GET /orders` de Northwind, le document décrit, d'après la déclaration de la commande :

| Dans la déclaration | Paramètres décrits |
|---|---|
| une énumération, `bind("status")` | `filter[status]`, `filter[status][in]`, `filter[status][ne]`, `filter[status][null]` |
| une date, `bind("order_date")` | `filter[order_date]`, puis `[between]`, `[gt]`, `[gte]`, `[in]`, `[lt]`, `[lte]`, `[ne]`, `[null]` |
| un nombre limité par `operators(GREATER_THAN)` | `filter[freight]` et `filter[freight][gt]` seulement |
| les tris | `sort`, avec les valeurs `order_date`, `-order_date`… |
| les relations | `include`, avec les valeurs `customer`, `details`… |
| les colonnes | `fields`, et `fields[customer]` pour les colonnes d'une relation |

Une comparaison que le type refuse n'est pas décrite : `filter[status][gt]` n'existe pas dans le document, comme l'URL est refusée avec une erreur 400.

- **Relation multiple** : un filtre à travers une relation multiple est décrit par `filter[nom][some]`, `filter[nom][none]` et `filter[nom][every]`. La description de chaque paramètre cite les comparaisons permises après le mot.
- **Filtre à toi** : un filtre `custom(…)`, `anyMatch(…)` ou `compare(…)` est décrit par un seul paramètre `filter[nom]`, sans détail de comparaison, parce que son code fixe ce qu'il fait.

## Ce que le module ne décrit pas

- Les routes fonctionnelles (`RouterFunction`) : le module agit sur les méthodes de contrôleur annotées (`@GetMapping`…), pas sur une route écrite dans une classe à part.
- `pageable` : c'est `springdoc` qui le décrit, comme pour tout contrôleur Spring Data.
- Les valeurs permises d'un filtre : la déclaration ne les connaît pas, seulement leur type.
