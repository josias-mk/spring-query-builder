# Getting started

Northwind is the example shop of the library, in the GitHub repository `josias-mk/spring-query-builder` (folder `examples/northwind`): customers, orders and products. Every example of the documentation comes from it. The steps, from the Spring Boot application to the first response of the API, are the same with Spring Data JPA and with jOOQ (a Java library for writing SQL queries); only the code changes, depending on whether your application uses one or the other.

## The need

In Northwind, the route `GET /orders` returns the orders. A client of its API wants the orders of French customers, newest first, with the name of the customer of each order. It writes this in the URL:

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
```

- `filter[country]=France` keeps only the orders of French customers.
- `sort=-order_date` sorts by order date. The minus sign puts the newest first.
- `include=customer` loads the customer of each order.

You write once the declaration of what the URL is allowed to ask. On each call, the URL of the client is compared with your declaration: what is not in it is rejected. You receive the rest in a `Query` of the module of your tool (`io.github.josiasmk.querybuilder.jpa.Query` with JPA, `io.github.josiasmk.querybuilder.jooq.Query` with jOOQ). It gives you the condition and the order in the types of your tool: a Spring Data `Specification` with JPA, a jOOQ `Condition` and sort fields with jOOQ. You give them to your query, which runs as usual: a Spring Data repository (your `JpaRepository` interface) with JPA, `dsl.select(…)` with jOOQ.

There are six steps, the same with both tools:

1. **Add the dependency**: one or two modules, depending on your tool.
2. **Turn the library on**: an annotation on the class of your application.
3. **Write what the URL may ask**: the declaration, with `QueryDeclaration.of(…)` and `bind(…)`.
4. **Receive the read URL in the controller**: a `Query` parameter, the one of the module of your tool.
5. **Choose what the API returns**: you write the query with the pieces the library gives you.
6. **Answer when the URL is rejected**: a 400 or 422 error, with a message.

Choose the path of your tool. Each gives the complete code and the real responses:

- [Getting started with JPA](/en/start-jpa): two dependencies, `declaration()` as a `default` method of the Spring Data repository, `findAll` to execute.
- [Getting started with jOOQ](/en/start-jooq): one dependency, Java 21, a repository class of yours, `select` to execute.

## Next

Each part of the declaration has its page, which shows everything the client can write:

- [Filters](/en/filters): compare (`filter[freight][gt]=30`), give several values, search in several fields.
- [Write your own filter](/en/custom-filters): a filter that does not compare a single field.
- [Sorts](/en/sorts): sort on several fields, a default sort.
- [Relations](/en/relations): load a to-many relation, a relation of a relation, filter through a to-many relation.
- [Columns](/en/columns): read only some columns with `fields`.
- [Computations](/en/computations): add a number of rows or a sum with `include`.
- [Exceptions](/en/validate): what the library rejects, with the reason and the HTTP code (400 or 422).

