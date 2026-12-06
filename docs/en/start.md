# Getting started

This page starts from a Spring Boot application and goes to the first response. It follows the Northwind example of the GitHub repository: a shop, its customers and their orders. The path is the same with Spring Data JPA and with jOOQ; the code depends on your tool.

## The need

Your API has a route `GET /orders` that returns the orders. A client of your API wants the orders of French customers, newest first, with the name of the customer of each order. It writes this in the URL:

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
```

- `filter[country]=France` keeps only the orders of French customers.
- `sort=-order_date` sorts by order date. The minus sign puts the newest first.
- `include=customer` loads the customer of each order.

You write once the declaration of what the URL is allowed to ask. On each call, the library reads the URL, rejects what is not in your declaration, and gives you the condition and the order as objects of your tool: a Spring Data `Specification` and `Sort` with JPA, a jOOQ `Condition` and sort fields with jOOQ. You give them to your query, which runs as usual: a Spring Data repository (your `JpaRepository` interface) with JPA, `dsl.select(…)` with jOOQ.

There are six steps, the same with both tools:

1. **Add the dependency**: one or two modules, depending on your tool.
2. **Turn the library on**: an annotation on the class of your application.
3. **Write what the URL may ask**: the declaration, with `UrlQuery.of(…)` and `bind(…)`.
4. **Receive the read URL in the controller**: a `ParsedQuery` parameter.
5. **Choose what the API returns**: you write the query with the pieces the library gives you.
6. **Answer when the URL is rejected**: a 400 or 422 error, with a message.

Choose the path of your tool, with its complete code, its real responses and what is specific to it:

- [Getting started with JPA](/en/start-jpa): two dependencies, `urlQuery()` as a `default` method of the Spring Data repository, `findAll` to execute.
- [Getting started with jOOQ](/en/start-jooq): one dependency, Java 21, a repository class of yours, `select` to execute.

## Next

Each part of the declaration has its page, which shows everything the client can write:

- [Filters](/en/filters): compare (`filter[freight][gt]=30`), give several values, search in several fields.
- [Write your own filter](/en/custom-filters): a filter that does not compare a single field.
- [Sorts](/en/sorts): sort on several fields, a default sort.
- [Relations](/en/relations): load a to-many relation, a relation of a relation, filter through a to-many relation.
- [Columns](/en/columns): read only some columns with `fields`.
- [Computations](/en/computations): add a number of rows or a sum with `include`.
- [Errors 400 and 422](/en/validate): every case of rejection.

