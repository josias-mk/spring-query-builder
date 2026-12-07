# Spring Query Builder

Reads what the client asks for in the URL (`?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date`), rejects what is not declared, checks the values, and returns a standard Spring Data `Specification` and `Sort`, or the pieces of a jOOQ query. It runs no SQL query: Spring Data or jOOQ does.

Documentation: [English](https://josias-mk.github.io/spring-query-builder/en/) · [Français](https://josias-mk.github.io/spring-query-builder/fr/)

## Modules

| Module | Role |
|---|---|
| `query-builder-core` | the declaration, the conditions, the validation; no database |
| `query-builder-jpa` | the read query for Spring Data JPA (`jpa.Query`): the conditions, the sort and the join of the single-entity relations as a `Specification` |
| `query-builder-jooq` | the read query for jOOQ (`jooq.Query`): the same conditions as a jOOQ `Condition`, sort fields and selected fields (Java 21) |
| `query-builder-web` | the controller receives the reading of the URL as an argument (Spring MVC, with the JPA module or the jOOQ module) |
| `query-builder-openapi` | describes the filters, sorts, relations and columns a URL may ask in the OpenAPI document of springdoc |
| `examples/northwind` | the example application of the documentation, organised by function like Spring PetClinic, tested over HTTP (not published) |

## Status

Version 0.2.0 is on Maven Central (`io.github.josias-mk`). Built and tested with Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7), on Java 17 or later; the jOOQ module (jOOQ 3.21) needs Java 21 or later.

## Build

```
./gradlew build
```

The integration tests start a PostgreSQL 17 container: Docker must be running. `./gradlew :query-builder-jpa:testMysql` and `./gradlew :query-builder-jooq:testMysql` run the same tests on MySQL 8.4.
