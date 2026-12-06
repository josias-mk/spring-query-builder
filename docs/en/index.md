# What the library does

Your API returns orders. Its clients want to choose what they receive: only some orders, in some order, with some extra information. They write it in the URL:

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
```

Spring Query Builder reads this URL for you:

```
GET /orders?filter[country]=France&sort=-order_date&include=customer
  │
  ▼ the library reads the URL and compares it with your urlQuery() declaration
  │    a name missing from the declaration → 400 error, your method is not called
  │    an unreadable value               → 422 error
  │    otherwise: the condition = the orders of French customers, with their customer
  │               the order     = from newest to oldest
  ▼ your tool runs it (Spring Data JPA or jOOQ)
  │    JPA : orders.findAll(condition, order)
  │    jOOQ: dsl.select(columns).from(orders).where(condition).orderBy(order)
  ▼
orders 12, 9, 8, 7, 4 and 3, each with its customer
```

The library writes and runs no SQL query. It gives you standard objects of your tool: a Spring Data `Specification` and `Sort` with JPA, a jOOQ `Condition` and sort fields with jOOQ. Your query does the rest, as usual.

## What the client may ask

- **Filter**: `filter[status]=SHIPPED`, `filter[freight][gt]=30`. See [Filters](/en/filters).
- **Sort**: `sort=-order_date,freight`. See [Sorts](/en/sorts).
- **Load relations**: `include=customer`. See [Relations](/en/relations).
- **Choose the columns**: `fields=id,status`. See [Columns](/en/columns).
- **Add computations**: `include=details_count`. See [Computations](/en/computations).

The client may ask only for what you allowed, in `urlQuery()`. The page and its size are not read by the library: Spring Data reads them with JPA, your code reads them with jOOQ.

## Where to start

[Getting started in six steps](/en/start) goes from a Spring Boot application to the first response, with Spring Data JPA ([Getting started with JPA](/en/start-jpa)) or with jOOQ ([Getting started with jOOQ](/en/start-jooq)).

Each page of the docs first explains the concept, for everyone. When your tool has something specific, the page has two child pages in the menu: "With JPA" and "With jOOQ".

## Versions

Written and tested with Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7), on Java 17 or later. The jOOQ module (jOOQ 3.21) needs Java 21 or later. The tests run on PostgreSQL and MySQL.

## Sources

- [Spring Data JPA, Specifications](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html)
- [Spring Data, adding a method to a repository](https://docs.spring.io/spring-data/commons/reference/repositories/custom-implementations.html)
- [Spring Data Commons, property paths](https://docs.spring.io/spring-data/commons/reference/property-paths.html)
