# A complete example

The Northwind application of the repository (`examples/northwind`) sells goods to customers ([its model](/en/model): diagram of the entities and their code). It shows, from end to end, what an HTTP request goes through: the client's URL, the configuration, the controller, the declaration of what the URL may ask, the query, and the response.

A client opens the first page, of two orders, of the orders of French customers whose freight is above 20, newest first, with the customer of each order:

```
GET /orders?filter[country]=France&filter[freight][gt]=20&include=customer&sort=-order_date&paginate=2
```

`paginate` is the name Northwind gives to the page size (a Spring Data setting, explained in [A complete example with JPA](/en/example-jpa)). The other pages write `size`, the default name.

The path is the same with Spring Data JPA and with jOOQ:

```
the client's URL
  │
  ▼ the controller receives the read URL (a Query with JPA, a Query with jOOQ)
  │    a name missing from the declaration → 400 error; an unreadable value → 422 error
  ▼ the repository writes the query with the pieces of the library
  │    the condition (`specification()` with JPA, `filters()` with jOOQ), the order, and with jOOQ the columns
  ▼ the response: orders 12 and 8, with their customer
```

The two complete examples, with all their files:

- [A complete example with JPA](/en/example-jpa): the Northwind application, its files and twenty-two requests with their responses.
- [A complete example with jOOQ](/en/example-jooq): the same path written with jOOQ.
- [The example model](/en/model): the diagram of the 13 Northwind entities and the code of the entities the pages mention.
