# Describe the API with OpenAPI

An OpenAPI document describes the routes of an HTTP API, their parameters and their responses. With Spring, `springdoc-openapi` produces it from the controllers. The `query-builder-openapi` module tells it which URL parameters your declaration allows.

## Why a module

Without the module, `springdoc` describes the `GET /orders` route of Northwind badly. It puts a required `query` parameter in it, of type `QueryOrder`: this is the `query` parameter of your controller, which the client never writes in the URL. It describes no `filter[…]`, no `sort`, no `include`. The documentation of the API then says the opposite of what the client writes in the URL.

With the module, this parameter disappears from the document, and each route describes what its `declaration()` declaration allows. You do not write it twice.

## Add the dependency

With Gradle:

```kotlin
dependencies {
    implementation("io.github.josias-mk:query-builder-openapi:0.2.0")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-api:3.1.1")
}
```

With Maven:

```xml
<dependency>
    <groupId>io.github.josias-mk</groupId>
    <artifactId>query-builder-openapi</artifactId>
    <version>0.2.0</version>
</dependency>
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-api</artifactId>
    <version>3.1.1</version>
</dependency>
```

`springdoc-openapi` 3.1 is the version tested with Spring Boot 4.1. The module turns itself on when `springdoc` is in the application and `@EnableQuerySupport` is set ([Getting started](/en/start-jpa#_2-turn-the-library-on)). There is nothing else to write.

## What the document contains

For the `GET /orders` route of Northwind, the document describes, from the declaration of the order:

| In the declaration | Parameters described |
|---|---|
| an enum, `bind("status")` | `filter[status]`, `filter[status][in]`, `filter[status][ne]`, `filter[status][null]` |
| a date, `bind("order_date")` | `filter[order_date]`, then `[between]`, `[gt]`, `[gte]`, `[in]`, `[lt]`, `[lte]`, `[ne]`, `[null]` |
| a number limited by `operators(GREATER_THAN)` | `filter[freight]` and `filter[freight][gt]` only |
| the sorts | `sort`, with the values `order_date`, `-order_date`… |
| the relations | `include`, with the values `customer`, `details`… |
| the columns | `fields`, and `fields[customer]` for the columns of a relation |

A comparison that the type refuses is not described: `filter[status][gt]` does not exist in the document, because the URL is refused with a 400 error.

- **To-many relation**: a filter through a to-many relation is described by `filter[name][some]`, `filter[name][none]` and `filter[name][every]`. The description of each parameter names the comparisons allowed after the word.
- **Filter of your own**: a `custom(…)`, `anyMatch(…)` or `compare(…)` filter is described by a single `filter[name]` parameter, with no comparison detail, because its code fixes what it does.

## What the module does not describe

- Functional routes (`RouterFunction`): the module acts on annotated controller methods (`@GetMapping`…), not on a route written in a separate class.
- `pageable`: `springdoc` describes it, as for any Spring Data controller.
- The allowed values of a filter: the declaration does not know them, only their type.
