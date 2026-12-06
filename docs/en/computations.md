# Computations: `includable.count` and the others

A computation is a value the database computes for each row: the number of lines of an order, the sum of their quantities, the highest price. The client asks for it with `include`, like a relation.

A client wants, for the first three orders, their number of lines and the total quantity ordered. It writes:

```
GET /orders/columns?fields=id&include=details_count,quantity_total&sort=order_date&size=3
```

The API answers:

```json
[{"id":1,"details_count":2,"quantity_total":14},{"id":2,"details_count":3,"quantity_total":31},{"id":3,"details_count":1,"quantity_total":5}]
```

Order 1 has two lines: 12 Chai and 2 Ikura, 14 items in all.

This page explains what the client writes and what it receives: it is the same with JPA and with jOOQ. The complete code, and what is specific to your tool, are in [Computations with JPA](/en/computations-jpa) and [Computations with jOOQ](/en/computations-jooq). A computation is not a field of the table: it is read with the columns your tool gives you (`Translator.of(query).columns()` with jOOQ), not with Spring Data's `findAll`.

## The possible computations

Each computation takes two arguments: the name the client writes in `include`, then the path of what is computed.

- `includable.count(name, path)` counts. `includable.count("details_count", "details")` counts the lines of each order.
- `includable.sum(name, path)` adds up. `includable.sum("quantity_total", "details.quantity")` adds up the quantities of the lines.
- `includable.avg(name, path)` takes the average.
- `includable.min(name, path)` and `includable.max(name, path)` give the smallest and the largest value. `includable.max("max_price", "details.unitPrice")` gives the highest unit price: 31.00 for order 1, 62.50 for order 2.
- `includable.exists(name, path)` says whether there is at least one element: `true` or `false`.

A name that is not declared gives a 400 error, with the list of everything `include` accepts:

```json
{"detail":"undeclared parameter: include=nope; allowed: details, details_count, has_big_line, max_price, quantity_total, state","instance":"/orders/columns","status":400,"title":"Bad Request","parameter":"include=nope"}
```

A computation and a relation cannot have the same name: it is an [error in `urlQuery()`](/en/filters#an-error-in-urlquery), with the message `include declared twice: details`.

## The path

The path starts from the entity and goes through at least one relation. It may go through a to-many relation or a relation to a single entity, at any depth. For example, `includable.sum("quantity_total", "subordinates.orders.details.quantity")` on an employee adds up the quantities of the orders of its subordinates.

What the path must reach depends on the computation:

- `count` and `exists` end on a relation (`details`) or on an element collection (`tags`).
- `sum` and `avg` end on a number.
- `min` and `max` end on a number, a date or a text: `includable.min("first_company", "customer.companyName")` is accepted.

These paths are [errors in `urlQuery()`](/en/filters#an-error-in-urlquery):

- a field of the order itself, without a relation: `includable.max("last", "orderDate")` gives `max needs a path through a relation: orderDate`;
- a sum on a relation instead of a field: `sum needs an attribute, not a relation: details`;
- a sum on a text: `sum needs a number: customer.companyName`;
- a field that does not exist: `No property 'detials' found for type 'Order'` with JPA, `No property 'nope' found for table 'orders'` with jOOQ.

## Limit, write, sort: the code of your tool

- **Count only some rows**: `.where(condition)` limits the computation to the elements that meet the condition. `has_big_line` says, for example, whether the order has at least one line of 10 items or more. The condition is written with your tool.
- **A computation of your own**: for a value that is neither a count nor a sum, you write the expression yourself with `includable.custom(name, …)`. `state` is, for example, `"open"` when the order has no shipping date.
- **Sort or filter on a computation**: the library does not do it. Your query does, with the expression your tool returns for the computation.

The code of these three cases is in [Computations with JPA](/en/computations-jpa) and [Computations with jOOQ](/en/computations-jooq).

## When there is nothing to compute

When an order has no line, `count` is 0 and `exists` is `false`. `sum`, `avg`, `min` and `max` are `null`, as in SQL. The tests of the library check it; no Northwind order is without lines.

## Computations of a relation

`include=orders.details_count` on a customer computes the number of lines of each order of the customer, not of the customer itself. This case has its own page: [Computations of a relation](/en/computations-relations).

