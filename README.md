# Spring Query Builder

Reads what the client asks for in the URL (`?filter[status]=SHIPPED&include=customer&sort=-order_date`), rejects what is not declared, checks the values, and returns a standard Spring Data `Specification` and `Sort`. It runs no query: Spring Data does.

Documentation: [English](https://mk-josias.github.io/spring-query-builder/en/) · [Français](https://mk-josias.github.io/spring-query-builder/fr/)

## Modules

| Module | Role |
|---|---|
| `query-builder-core` | the declaration, the conditions, the validation; no database |
| `query-builder-jpa` | translates the conditions into a Spring Data JPA `Specification` |
| `query-builder-web` | the controller receives the reading of the URL as an argument (Spring MVC) |
| `examples/northwind` | the example application of the documentation, organised by function like Spring PetClinic, tested over HTTP (not published) |

## Status

Version 0, not published. Requires Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7) and Java 17.

## Build

```
./gradlew build
```

The integration tests start a PostgreSQL 17 container: Docker must be running. `./gradlew :query-builder-jpa:testMysql` runs the same tests on MySQL 8.4.
