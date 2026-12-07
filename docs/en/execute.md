# Execute: what the library gives you

You write and run the query. The library reads the URL and gives you the pieces your tool needs: the condition, the order and the columns.

## The pieces

The `query` parameter of your controller is the `Query` of the module of your tool, JPA or jOOQ. It gives you the pieces:

- **the condition**: `query.specification()` with JPA, `query.filters()` with jOOQ. It holds the filters of the URL. With JPA, `query.specification()` is a Spring Data `Specification`. Besides the condition, `query.specification()` adds to the SQL query the `ORDER BY` of the `sort` parameter and a `JOIN` for each relation that points to a single entity (an order has a single customer), requested by `include`. It does not join the to-many relations such as `details`: the library loads them right after the page ([Relations with JPA](/en/relations-jpa)). With jOOQ, it is a jOOQ `Condition`;
- **the order**: with JPA, it is already in the `Specification`; for a Criteria query of your own, `query.orders(root, cb)` gives it. With jOOQ, `query.orders()` returns the sort fields of `sort`. In both cases the primary key follows, so that a row never appears on two pages;
- **the columns**: `query.selects()` with jOOQ. With JPA, `query.selects(root)` serves the column queries (see [Columns with JPA](/en/columns-jpa)).

## Put everything at once: `applyOn`

When you already have the query of your tool, `applyOn` puts the pieces on it:

- with JPA, `query.applyOn(criteriaQuery, root, cb)` puts the `where` and the `order by` on your Criteria query, and the `select` when the URL asked for `fields`;
- with jOOQ, `query.applyOn(dsl.selectQuery(orders))` puts the `select`, the `where` and the `order by`; the `from` stays yours.

## Add your own condition

The condition of the URL is only one piece of your query. You can add yours: `query.specification().and(…)` with JPA, `query.filters().and(…)` with jOOQ. A route can thus impose its own condition on top of the client's, for example never showing cancelled orders. The client cannot remove your condition: it does not come from the URL.

## The page and its size

The page and its size do not go through the library. With JPA, Spring Data reads them (`Pageable`). With jOOQ, you write `limit` and `offset` yourself.

## The code, depending on your tool

- [Execute with JPA](/en/execute-jpa): `findAll`, `findOne`, `findBy`, add a condition, and when `include` loads.
- [Execute with jOOQ](/en/execute-jooq): `select`, `from`, `where`, `orderBy`, `limit`.

## See also

- Read only some columns: [Columns](/en/columns).
- A sum or a grouping: [Sums and groupings](/en/totals).
