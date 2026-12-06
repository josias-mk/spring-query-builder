# Columns: `selectables`

The client of an API does not always need every field. A drop-down list, for example, only needs the number and the status of the orders. With the `fields` parameter, the client chooses the columns to read. The database then reads only these columns.

A client wants the number, the freight and the status of the two newest orders. It writes:

```
GET /orders/columns?fields=id,freight,status&sort=-order_date&size=2
```

The API answers:

```json
[{"id":12,"freight":70.00,"status":"NEW"},{"id":11,"freight":5.00,"status":"SHIPPED"}]
```

The SQL query that runs reads only these three columns:

```sql
select o1_0.id,o1_0.freight,o1_0.status from orders o1_0 order by o1_0.order_date desc nulls last offset ? rows fetch first ? rows only
```

This page explains what the client writes and what it receives: it is the same with JPA and with jOOQ. How to read the columns in your code, and the complete code, are in [Columns with JPA](/en/columns-jpa) and [Columns with jOOQ](/en/columns-jooq).

## Choose the columns: `fields`

The client separates the names with a comma. The columns come in the order of the URL: `fields=status,id` returns `{"status":"NEW","id":12}`. A name written twice counts once.

Without `fields`, the query reads every column of `selectables`, in the order the repository declares them. `GET /orders/columns?sort=-order_date&size=2` answers:

```json
[{"id":12,"order_date":"2026-07-15","shipped_date":null,"freight":70.00,"status":"NEW"},{"id":11,"order_date":"2026-07-01","shipped_date":"2026-07-04","freight":5.00,"status":"SHIPPED"}]
```

A column without a value is `null`. `fields=id,shipped_date&filter[status]=NEW` returns the three new orders, which have no shipping date yet:

```json
[{"id":4,"shipped_date":null},{"id":9,"shipped_date":null},{"id":12,"shipped_date":null}]
```

Filters and sorts also apply to columns that are not read. In `fields=id,shipped_date&filter[status]=NEW`, `status` filters the orders without being in the result.

A name that is not in `selectables` gives a 400 error. `fields=customer` answers:

```json
{"detail":"undeclared parameter: fields=customer; allowed: freight, id, order_date, shipped_date, status","instance":"/orders/columns","status":400,"title":"Bad Request","parameter":"fields=customer"}
```

This rejection always applies, even with `ignoreUnknownFilters()` and the other settings of [Unknown parameters](/en/ignore-unknown).

A column is a field stored in a column of the table, whatever its type: a text, a number, a date, an enum. A relation (`customer`), a to-many relation (`details`) or a path through a relation (`customer.companyName`) cannot be in `selectables`. To read a column of the customer, use [the columns of a relation](#the-columns-of-a-relation-fields-relation). These mistakes, like a column written twice, are [errors in `urlQuery()`](/en/filters#an-error-in-urlquery). What counts as a column depends on your tool: see [with JPA](/en/columns-jpa#what-counts-as-a-column).

## The columns of a relation: `fields[relation]`

The client of the API may also read columns of the Northwind customer of each order. It asks for the relation with `include`, then for its columns with `fields[customer]`:

```
GET /orders/columns?include=customer&fields=id,freight&fields[customer]=id,company_name&sort=-order_date&size=2
```

```json
[{"id":12,"freight":70.00,"customer.id":"BONAP","customer.company_name":"Bon app'"},{"id":11,"freight":5.00,"customer.id":"ALFKI","customer.company_name":"Alfreds Futterkiste"}]
```

The SQL query joins the customer once and reads only these four columns:

```sql
select o1_0.id,o1_0.freight,c1_0.id,c1_0.company_name from orders o1_0 left join customers c1_0 on c1_0.id=o1_0.customer_id order by o1_0.order_date desc nulls last offset ? rows fetch first ? rows only
```

The columns allowed for the relation are declared with `selectables("customer", …)`. The first argument is the name of the relation in `includables`. In the result, a column of the relation is called `relation.column`, for example `customer.company_name`.

The rules, all checked on Northwind:

- `include=customer` alone adds no column of the customer. `include=customer&fields=id` returns only `{"id":12}`.
- `fields[customer]` without `include=customer` is checked, then ignored: `fields=id&fields[customer]=id` returns only `{"id":12}`.
- `fields[customer]` without `fields` follows the same rule: every column of the order, plus those asked for the customer. `include=customer&fields[customer]=company_name` returns `id`, `order_date`, `shipped_date`, `freight`, `status` and `customer.company_name`.
- An unknown column of the relation gives a 400 error: `fields[customer]=garbage` answers `undeclared parameter: fields[customer]=garbage; allowed: company_name, id`.
- Only a relation to a single entity may have columns. A to-many relation would repeat each order as many times as it has lines. `fields[details]=quantity` gives a 400 error (`undeclared parameter: fields[details]; allowed: customer`), and `selectables("details", …)` is an [error in `urlQuery()`](/en/filters#an-error-in-urlquery).

Here, `include` loads no entity: the query returns columns. It only says which relations may add columns.

