# What the library does

Take an online shop whose API returns orders. The clients of this API want to choose what they receive: only some orders, in some order, with some extra information. They write it in the URL:

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
```

With Spring Query Builder, you declare once what the URL is allowed to ask. On each call, the library reads the URL of the client:

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
  │
  ▼ the library compares the URL with your declaration() declaration
  │    a name missing from the declaration → 400 error, your method is not called
  │    an unreadable value               → 422 error
  │    otherwise: the condition = the orders of French customers, with their customer
  │               the order     = from newest to oldest
  ▼ you run the query (Spring Data JPA or jOOQ)
  │    JPA : orders.findAll(condition, order)
  │    jOOQ: dsl.select(columns).from(orders).where(condition).orderBy(order)
  ▼
orders 12, 9, 8, 7, 4 and 3, each with its customer
```

You write and run the query as usual: the library writes and runs no SQL. It gives you the pieces, in the `query` parameter of your controller: with JPA, a Spring Data `Specification` (the condition, the join of the single-entity relations and the order); with jOOQ, a `Condition`, sort fields and columns.

## What the client may ask

- **Filter**: `filter[status]=SHIPPED`, `filter[freight][gt]=30`. See [Filters](/en/filters).
- **Sort**: `sort=-order_date,freight`. See [Sorts](/en/sorts).
- **Load relations**: `include=customer`. See [Relations](/en/relations).
- **Choose the columns**: `fields=id,status`. See [Columns](/en/columns).
- **Add computations**: `include=details_count`. See [Computations](/en/computations).

The client may ask only for what you allowed in `declaration()`. The page and its size (`page`, `size`) do not go through the library: Spring Data reads them with JPA, and your code reads them with jOOQ.

## Where to start

[Step by step](/en/start) goes from a Spring Boot application to the first response, with Spring Data JPA ([Getting started with JPA](/en/start-jpa)) or with jOOQ ([Getting started with jOOQ](/en/start-jooq)).

Each page explains the idea, which is the same with JPA and with jOOQ. When the code differs, the page has two child pages in the menu: "With JPA" and "With jOOQ".

## Versions

Written and tested with Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7), on Java 17 or later. The jOOQ module (jOOQ 3.21) needs Java 21 or later. The tests run on PostgreSQL and MySQL.

## Sources

- [Spring Data JPA, Specifications](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html)
- [Spring Data, adding a method to a repository](https://docs.spring.io/spring-data/commons/reference/repositories/custom-implementations.html)
- [Spring Data Commons, property paths](https://docs.spring.io/spring-data/commons/reference/property-paths.html)
