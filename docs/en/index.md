# What the library does

Spring Query Builder reads what the client asks for in the URL (`?filter[status]=SHIPPED&include=customer&sort=-order_date`), rejects what is not declared, checks the values, and returns standard Spring Data objects. It runs no query: Spring Data does.

```
GET /orders?filter[status]=SHIPPED&include=customer&sort=-order_date&paginate=15
  │
  ▼ JpaParsedQuery<Order> query         Spring Query Builder: reads and checks
  │                                     filter[debtor] → 400 · filter[ordered_from]=yesterday → 422
  │    .where()     → Specification     the filters, and the requested relations
  │    .sort()      → Sort              the order
  ▼
orders.findAll(where, pageRequest)      Spring Data, nothing more
  ▼
Page<Order>
```

In Spring MVC the controller receives `query` as an argument ([Spring MVC](/en/spring-mvc)); elsewhere, `urlQuery.read(params)` gives the same object.

The page and its size are not read by the library: Spring Data already reads them from the URL, with names you configure (see [Execute with Spring Data](/en/execute)).

Spring Boot 4.1 (Spring Data 2026.0, Hibernate 7) and Java 17 are required.

## Sources

- [Spring Data JPA, Specifications and the fluent API](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html)
- [Spring Data, fragments and the repository base class](https://docs.spring.io/spring-data/commons/reference/repositories/custom-implementations.html)
- [Spring Data Commons, property paths](https://docs.spring.io/spring-data/commons/reference/property-paths.html)
