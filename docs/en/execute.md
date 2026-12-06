# Execute: what the library gives you

The library does not read the database. It reads the URL and gives you the pieces your tool needs to write the query. You run it yourself.

## The pieces

`Translator.of(query)`, imported from the module of your tool, returns:

- **the condition**: `filters()`. It holds the filters of the URL. With JPA, it is a Spring Data `Specification`, and it also holds the loading of the relations requested by `include`. With jOOQ, it is a jOOQ `Condition`;
- **the order**: `sort()` with JPA (a Spring Data `Sort`), `orderBy()` with jOOQ. It is the order of `sort`, then the primary key, so that a row never appears on two pages;
- **the columns**: `columns()` with jOOQ only. With JPA, `selections(root)` serves the column queries (see [Columns with JPA](/en/columns-jpa)).

## Add your own condition

The condition of the URL is only one piece of your query. You can add yours: `filters().and(…)`. A route can thus impose its own condition on top of the client's, for example never showing cancelled orders. The client cannot remove your condition: it does not come from the URL.

## The page and its size

The library does not read the page or its size. With JPA, Spring Data reads them (`Pageable`). With jOOQ, you write `limit` and `offset` yourself.

## The code, depending on your tool

- [Execute with JPA](/en/execute-jpa): `findAll`, `findOne`, `findBy`, add a condition, and when `include` loads.
- [Execute with jOOQ](/en/execute-jooq): `select`, `from`, `where`, `orderBy`, `limit`.

## See also

- Read only some columns: [Columns](/en/columns).
- A sum or a grouping: [Sums and groupings](/en/totals).
