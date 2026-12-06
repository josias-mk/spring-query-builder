# Computations of a relation

A computation may be about the elements of a relation instead of the row itself. For example: for each customer, its orders, and for each order, its number of lines.

A client wants the first two customers by company name, each with its orders and the number of lines of each order. It writes:

```
GET /customers/with-orders?fields=id,company_name&include=orders,orders.details_count&sort=company_name&size=2
```

The API answers:

```json
[
  {"id":"FRUIT","company_name":"100% Fruit_Market","orders":[{"id":7,"details_count":2},{"id":8,"details_count":2},{"id":9,"details_count":3}]},
  {"id":"ALFKI","company_name":"Alfreds Futterkiste","orders":[{"id":1,"details_count":2},{"id":2,"details_count":3},{"id":11,"details_count":2}]}
]
```

`orders.details_count` reads "the `details_count` computation of each element of `orders`".

This page explains what the client writes and what it receives: it is the same with JPA and with jOOQ. The complete code is in [Computations of a relation with JPA](/en/computations-relations-jpa) and [Computations of a relation with jOOQ](/en/computations-relations-jooq). The declaration uses the second form of `includables`: first the name of the relation, as declared in `includables(bind(…))`, then the computations of each of its elements.

## What the client may write

- `include=orders,orders.details_count,orders.max_price` adds two computations to each order. For the customer `FRUIT`, order 7 has 2 lines and a highest price of 18.00; order 8, 2 lines and 81.00; order 9, 3 lines and 62.50.
- `include=orders` alone returns the orders with their `id` only: `{"id":"FRUIT","orders":[{"id":7},{"id":8},{"id":9}]}`.
- `include=orders.details_count` without `orders` is checked, then ignored: the response has no orders. It is the same rule as `fields[customer]` without `include=customer` on the [Columns](/en/columns) page.
- An unknown computation gives a 400 error that lists every allowed name: `include=orders.nope` answers `undeclared parameter: include=orders.nope; allowed: orders, orders.details_count, orders.max_price`.
- `include=details_count`, without the relation name in front, is also rejected: this computation exists only under `orders`.

A computation of the row itself and a computation of a relation may have the same name, because the name of the relation keeps them apart in the URL.

## What is refused in `urlQuery()`

These mistakes are [errors in `urlQuery()`](/en/filters#an-error-in-urlquery):

- computations under a relation that `includables` does not declare: `computations of an undeclared relation: orders`;
- something other than a computation under a relation, for example `bind(…)`: `only computations can be declared under a relation: orders`.

The relation may be a to-many relation, like `orders`, or a relation to a single entity.
