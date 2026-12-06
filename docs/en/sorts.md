# Sorts: `sortables`

A sort chooses the order of the rows. The client writes it in the URL with the `sort` parameter.

A client wants the orders from newest to oldest. It writes:

```
GET /orders?sort=-order_date
```

The API returns orders 12, 11, 10, and so on down to order 1, placed on 10 January 2026.

This page explains what the client writes and what it receives: it is the same with JPA and with jOOQ. The complete code of the declaration is in [Sorts with JPA](/en/sorts-jpa) and [Sorts with jOOQ](/en/sorts-jooq).

`bind` links the URL name to the field, as for a filter. `bind("order_date")` sorts on the `orderDate` field. `bind("company", "customer.companyName")` sorts on the company name of the customer of the order: the client writes `sort=company`.

A name that is not in `sortables` gives a 400 error. `sort=shipped_date` answers:

```json
{"detail":"undeclared parameter: sort=shipped_date; allowed: company, freight, id, order_date","instance":"/orders","status":400,"title":"Bad Request","parameter":"sort=shipped_date"}
```

## Write the sort in the URL

Without a sign, the sort is ascending: `sort=order_date` returns the oldest order first. The minus sign makes it descending: `sort=-order_date` returns the newest first.

The client may sort on several fields, separated by a comma. The second field orders the rows that have the same value in the first. `sort=-company,-order_date` sorts by company name, from Z to A, then, for the same company, from the newest order to the oldest. It returns 10, 6, 5, 12, 4, 3, 11, 2, 1, 9, 8, 7: "Hanari Carnes" (10), then the two orders of "Ernst Handel" (6, then 5), and so on.

A name written twice counts once, in the first direction written: `sort=freight,-freight` sorts like `sort=freight`.

## The default sort: `defaultSort`

`defaultSort(…)` gives the order to use when the client does not write `sort`, or writes it empty (`sort=`). With `defaultSort("-order_date")`, `GET /orders` returns the orders from newest to oldest, like `sort=-order_date`.

Without `defaultSort` and without `sort` in the URL, the rows are sorted by their primary key (see [Two rows with the same value](#two-rows-with-the-same-value)).

## Rows without a value

A row without a value in the sorted field always comes last, whether the sort is ascending or descending. Order 6 has no freight: it is last with `sort=freight` and also with `sort=-freight`. The library asks your tool for this on every sort: `nullsLast` of Spring Data with JPA, `nullsLast()` of jOOQ with jOOQ. The tests of the library check it on PostgreSQL and on MySQL.

## Two rows with the same value

When two rows have the same value in the sorted field, the database does not guarantee their order. From one page to the next, a row could be shown twice while another would never be shown.

The library prevents it: it adds the primary key at the end of every sort (with JPA, the field marked `@Id` or `@EmbeddedId`; with jOOQ, the primary key of the table), unless the sort already contains it. `sort=company` becomes `order by company, id`.

A real example on Northwind, with PostgreSQL. "100% Fruit_Market" has three orders: 7, 8 and 9. The client reads them two by two, sorted by company:

```
GET /orders?sort=company&size=2           →  orders 7, 8
GET /orders?sort=company&size=2&page=1    →  orders 9, 1
```

Each order is on one page only.

## A sort through a relation

A sort may go through a relation to a single entity. `bind("company", "customer.companyName")` goes through the customer of the order.

A sort cannot go through a to-many relation. An order has several lines: `bind("quantity", "details.quantity")` has no meaning, because there are several quantities per order. It is an [error in `urlQuery()`](/en/filters#an-error-in-urlquery), with the message `a sort cannot go through a list`.

## Your own sort: `custom`

When the order does not come from a single field, you write it yourself with `custom(name, …)`. For example, sort the customers by the length of their company name: `GET /customers?sort=name_length` returns `BONAP` ("Bon app'", 8 characters), `ERNSH`, `HANAR`, `FRUIT`, then `ALFKI` ("Alfreds Futterkiste", 19 characters). `sort=-name_length` returns the reverse order.

A sort of yours takes its place in the URL like the others: `sort=name_length,company_name` sorts first by length, then by name. The code of the sort depends on your tool: see [Sorts with JPA](/en/sorts-jpa#your-own-sort-custom) and [Sorts with jOOQ](/en/sorts-jooq#your-own-sort-custom).

Two sorts with the same name are an [error in `urlQuery()`](/en/filters#an-error-in-urlquery), with the message `sort declared twice: name_length`.
