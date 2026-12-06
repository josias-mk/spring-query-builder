# Filters: `filterables`

A filter keeps only some rows. The client writes it in the URL as `filter[name]=value`.

A client wants the shipped orders of French customers. It writes:

```
GET /orders?filter[status]=SHIPPED&filter[country]=France
```

The API returns orders 3, 7 and 8. They are the only orders that are both shipped and placed by a French customer.


## The declaration of this page

The whole page uses this declaration. `model` is `Jpa.model(Order.class)` with JPA and `Jooq.model(orders)` with jOOQ; the rest is identical. The controller and `OrderResponse` are those of [Getting started with JPA](/en/start-jpa) or of [Getting started with jOOQ](/en/start-jooq).

```java
UrlQuery.of(model)
        // what the client may write in filter[...]
        .filterables(
                bind("status"),
                bind("order_date"),
                bind("shipped_date"),
                // only equality and gt are allowed on the freight
                bind("freight").operators(GREATER_THAN),
                // filter[freight_over]=20 always means "greater than 20", with no brackets
                bind("freight_over", "freight").compare(GREATER_THAN),
                // through the customer of the order, and its address
                bind("country", "customer.address.country"),
                bind("city", "customer.address.city"),
                // a comma stays in the value: the text is not cut into several values
                bind("street", "customer.address.street").noSeparator(),
                // several customers are separated by ; so that a comma stays in a value
                bind("customer", "customer.id").separator(";"),
                // keeps an order if the text is in the company name of the customer or the last name of the employee
                anyMatch("search", contains("customer.companyName"), contains("employee.lastName")))
        .sortables(bind("order_date"))
        .includables(bind("customer"))
        .build();
```

The paths follow your tool. With JPA, the address is an object stored in the customer: `customer.address.country`. With jOOQ, the address is columns of the `customers` table: `customer.country`, `customer.city` and `customer.street`. The complete code of each tool is in [What the URL may ask with JPA](/en/declare-jpa) and [with jOOQ](/en/declare-jooq).

The data is that of the Northwind example: 12 orders, placed by 5 customers. The French customers are `BONAP` (Marseille) and `FRUIT` (Lyon).

## Link a URL name to a field: `bind`

`bind` links the name the client writes in the URL to the entity field it compares.

- With one argument, the URL name stands for the field of the same name. `bind("status")` compares `filter[status]` with the `status` field of the order. `bind("order_date")` compares `filter[order_date]` with the `orderDate` field: the name with an underscore stands for the field written in `camelCase`.
- With two arguments, the second is the path of the field. `bind("country", "customer.address.country")` compares `filter[country]` with the country of the address of the customer of the order. Each dot goes from one entity to the next.

A name can be used by one filter only. Two filters with the same name are an [error in `urlQuery()`](#an-error-in-urlquery).

A filter, a sort and a relation may have the same name, because they do not mix. Here, `filter[customer]` filters by customer, and `include=customer` loads the customer.

When the client writes several filters, a row must match all of them. `filter[status]=SHIPPED` alone returns 8 orders. `filter[country]=France` alone returns 6. Both together return 3.

A name that is not in `filterables` gives a 400 error. `filter[debtor]=57` answers:

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

## Ambiguous filters: what the library does

| Request | Result |
|---|---|
| Several filters | a row must match all of them |
| Several values | `[eq]`, `[in]`, `[exact]`, `[contains]`, `[starts]`, `[ends]`: any of the values; `[ne]`: none of them |
| Empty value, `filter[status]=` | filters nothing |
| Extra comma, `ar,,on` | ignored; only commas: 422 error |
| Spaces around a value | removed |
| `[ne]` and a row without a value | the row is kept |
| Reversed `[between]` | 422 error |
| One-value comparison, repeated parameter | 422 error |
| Text: `[eq]`, `[ne]`, `[in]`, `[contains]`, `[starts]`, `[ends]` | ignore upper and lower case |
| `[exact]` on a text | follows the database: PostgreSQL tells `France` from `france`, MySQL does not |
| To-many relation | `[some]`, `[none]` or `[every]` required: [Through a to-many relation](#through-a-to-many-relation-some-none-every) |

## Choose the comparison

Without brackets, `filter[name]=value` keeps the rows equal to the value. `filter[freight]=22` returns order 7, the only one whose freight is 22.

The client may write another comparison in brackets, after the name. `filter[order_date][gte]=2026-06-01` returns the orders placed on 1 June 2026 or later: orders 10, 11 and 12.

The possible comparisons depend on the type of the field:

| In the URL | Meaning | Text | Number, date, time | Enum, boolean, UUID |
|---|---|---|---|---|
| `[eq]`, or nothing | equal to | yes | yes | yes |
| `[ne]` | different from | yes | yes | yes |
| `[in]` | equal to one of the values | yes | yes | yes |
| `[gt]` | greater than | no | yes | no |
| `[gte]` | greater than or equal to | no | yes | no |
| `[lt]` | less than | no | yes | no |
| `[lte]` | less than or equal to | no | yes | no |
| `[between]` | between two values, included | no | yes | no |
| `[null]` | empty or not empty | yes | yes | yes |
| `[contains]` | contains | yes | no | no |
| `[starts]` | starts with | yes | no | no |
| `[ends]` | ends with | yes | no | no |
| `[exact]` | equal, as the database compares | yes | no | no |

Examples, all run on Northwind:

- `filter[order_date][between]=2026-02-01,2026-03-31` returns the orders placed in February and March: 2, 3, 4 and 5. The lower bound comes first: `filter[order_date][between]=2026-03-31,2026-02-01` answers with a 422 error and the message `expected from before to: 2026-03-31,2026-02-01`.
- `filter[order_date][lt]=2026-02-01` returns order 1, the only one placed in January.
- `filter[status][in]=NEW,CANCELLED` returns the new or cancelled orders: 4, 6, 9 and 12.
- `filter[shipped_date][null]=true` returns the orders that have no shipping date: 4, 6, 9 and 12. With `false`, it returns the 8 others. `[null]` also accepts `1`, `yes` and `on` for true, and `0`, `no` and `off` for false.
- `filter[city][starts]=ly` returns the orders of the customers in Lyon: 7, 8 and 9. On a text, `eq`, `ne`, `in`, `contains`, `starts` and `ends` ignore upper and lower case: `filter[city][ends]=EILLE` returns the orders of the customers in Marseille.
- `filter[country]=france` returns the same 6 orders as `filter[country]=France`: 3, 4, 7, 8, 9 and 12. `filter[country][exact]=France` returns them too.

A comparison the type does not accept gives a 400 error. `status` is an enum, so `filter[status][gt]=NEW` answers:

```json
{"detail":"undeclared parameter: filter[status][gt]; allowed: eq, in, ne, null","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[status][gt]"}
```

### The cost of a comparison that ignores case

On a text, `[eq]`, `[ne]` and `[in]` compare `lower(column)`: the database no longer uses the index of the column. Time measured for a country name, on 1 million rows and 500 different countries (PostgreSQL 17, MySQL 8.4):

| Comparison | PostgreSQL | MySQL |
|---|---|---|
| `[exact]`, with the index of the column | 1.7 ms | 0.35 ms |
| `[eq]`, without an index on `lower(column)` | 54 ms | 161 ms |
| `[eq]`, with an index on `lower(column)` | 1.9 ms | 18 ms |

For a filter on an identifier or a code, use `[exact]` or `compare(EXACT)`. To keep the search that ignores case on a big table, create an index on `lower(column)`: `create index c_lower on c (lower(country))` with PostgreSQL; with MySQL, `index c_lower ((lower(country)))` in the definition of the table.

### Through a to-many relation: `[some]`, `[none]`, `[every]`

When the filter goes through a to-many relation, for example the lines of an order, the client writes one more word between the name and the comparison: `filter[name][every][gt]=5`.

- `[some]`: at least one line matches the comparison.
- `[none]`: no line matches it.
- `[every]`: every line matches it.

The word is required through a to-many relation or an element collection, and refused on a plain field (400 error). The examples with their declaration, and the rule "several filters on the same line", are in [Relations](/en/relations#filter-through-a-to-many-relation).

## Limit the comparisons: `operators`

Sometimes you do not want the client to use every comparison of the type. `operators(…)` gives the list of those it may write. Equality is always allowed.

In the declaration of this page, `bind("freight").operators(GREATER_THAN)` allows only equality and `[gt]` on the freight:

- `filter[freight][gt]=30` returns the orders whose freight is above 30: 2, 5, 8, 10 and 12.
- `filter[freight][lt]=30` is rejected, with the list of what is allowed:

```json
{"detail":"undeclared parameter: filter[freight][lt]; allowed: eq, gt","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[freight][lt]"}
```

You cannot give `operators(…)` a comparison the type refuses. `bind("freight").operators(CONTAINS)` is an [error in `urlQuery()`](#an-error-in-urlquery), because `contains` has no meaning for a number.

## Fix the comparison: `compare`

With `compare(…)`, you choose the comparison, and the client writes no brackets. The name of the filter then says what it does.

`bind("freight_over", "freight").compare(GREATER_THAN)` creates the filter `freight_over`, which keeps the orders whose freight is above the value. `filter[freight_over]=30` returns the same orders as `filter[freight][gt]=30`: 2, 5, 8, 10 and 12. `filter[freight_over][gt]=30`, with brackets, is rejected with a 400 error.

The comparison given to `compare` is one of `IS`, `IS_NOT`, `GREATER_THAN`, `AT_LEAST`, `LESS_THAN`, `AT_MOST`, `CONTAINS`, `STARTS_WITH`, `ENDS_WITH` or `EXACT`. `BETWEEN` is refused, because it needs two values. `compare` combines neither with `operators` nor with `separator`. Both cases are [errors in `urlQuery()`](#an-error-in-urlquery).

## Search in several fields: `anyMatch` and `allMatch`

A search box often looks for the same text in several places. `anyMatch(name, …)` keeps a row if at least one of the fields matches. `allMatch(name, …)` keeps a row if all the fields match.

In the declaration of this page, `filter[search]` looks for the text in the company name of the customer or in the last name of the employee who took the order. `filter[search]=ha` returns orders 5, 6, 8, 10 and 11:

- 5 and 6 are placed by "Ernst Handel", and 10 by "Hanari Carnes";
- 8 and 11 are taken by the employee "Buchanan".

Each field of the search is written with a comparison imported from `FilterRules`: `eq`, `ne`, `exact`, `gt`, `gte`, `lt`, `lte`, `contains`, `starts` or `ends`. The client writes no brackets on a search.

## Give several values

The client may give several values in three ways, which all return the shipped or new orders (11 orders):

- with a comma: `filter[status]=SHIPPED,NEW`;
- by repeating the parameter: `filter[status]=SHIPPED&filter[status]=NEW`;
- with empty brackets: `filter[status][]=SHIPPED&filter[status][]=NEW`.

A row is kept if it matches one of the values. This is also true for `contains`, `starts` and `ends`: `filter[city][contains]=ar,on` returns the orders of the customers in Marseille (`ar`) and in Lyon (`on`).

Some comparisons only make sense with one value: `gt`, `gte`, `lt`, `lte` and `null`. For them, a repeated parameter is rejected. `filter[freight][gt]=30&filter[freight][gt]=40` answers with a 422 error and the message `expected one value`.

### A value that contains a comma: `separator` and `noSeparator`

The comma separates the values. When a value may contain a comma, you change the separator of this filter or remove it.

- `separator(";")` gives the filter another separator. In the declaration of this page, `filter[customer]=ALFKI;BONAP` returns the orders of the customers `ALFKI` and `BONAP` (6 orders). `filter[customer]=ALFKI,BONAP` returns nothing, because it looks for a single customer whose id would be `ALFKI,BONAP`.
- `noSeparator()` always keeps the value whole. An address may contain a comma: with `noSeparator()` on `street`, `filter[street]=12 rue des Bouchers,Obere Str. 57` looks for a single address, which does not exist, and returns nothing. `filter[street]=12 rue des Bouchers` returns the orders of `BONAP`, which lives at this address.

An empty separator, `separator("")`, is an [error in `urlQuery()`](#an-error-in-urlquery): the message says to use `noSeparator()`.

### The spaces around a value

The spaces at the start and at the end of each value are removed. `filter[status][in]=NEW, CANCELLED` returns the same orders as `NEW,CANCELLED`: 4, 6, 9 and 12. The spaces inside a value stay: `filter[street]=12 rue des Bouchers` looks for this exact address.

## An empty value

An empty value filters nothing. `filter[status]=` returns the 12 orders, as if the filter were not written.

An extra comma does not create an empty value: `filter[city][contains]=ar,,on` returns the same as `ar,on`. But a value made only of separators is rejected: `filter[city]=,` answers with a 422 error and the message `no value between the separators`.

## Rows without a value and `[ne]`

A row that has no value in the field is equal to no value. So `[ne]`, "different from", keeps it.

Order 3 was shipped on 22 February 2026. `filter[shipped_date][ne]=2026-02-22` returns the 11 other orders, including the 4 orders that have no shipping date (4, 6, 9 and 12). To leave them out, the client adds `[null]=false`: `filter[shipped_date][ne]=2026-02-22&filter[shipped_date][null]=false` returns 7 orders.

`[ne]` accepts several values. A row is kept if it matches none of them: `filter[country][ne]=France,Brazil` returns the orders of the customers in Germany and Austria (1, 2, 5, 6 and 11).

## Value types

The library converts the text of the URL into the type of the entity field:

- text, numbers (`Integer`, `Long`, `Short`, `Byte`, `Double`, `Float`, `BigDecimal`, `BigInteger`), `Character` and `UUID`;
- `Boolean`, which accepts `true`, `1`, `yes`, `on` and `false`, `0`, `no`, `off`, ignoring upper and lower case;
- an enum, by the exact name of its value: `SHIPPED` is read, `shipped` is rejected;
- dates and times in ISO 8601: `LocalDate` (`2026-07-01`), `LocalTime`, `LocalDateTime` (`2026-07-01T10:00:00`), `OffsetDateTime`, `ZonedDateTime` and `Instant` (`2026-07-01T10:00:00Z`).

A value that cannot be converted gives a 422 error. `filter[order_date]=2026-7-1`, without the zeros, answers:

```json
{"detail":"unreadable value: 2026-7-1","instance":"/orders","status":422,"title":"Unprocessable Content","parameter":"filter.order_date"}
```

For another field type, you give your own conversion with `.conversion(…)` on `UrlQuery.of(…)`. Its `supports(type)` method says which types it can read. Without a conversion for the type of a filter, the application does not start: `filter since: no conversion for type java.util.Date: give the declaration a Conversion that supports it`. The rule also applies to the value of [your own filter](/en/custom-filters).

For a filter that does not simply compare a field, for example `filter[place]=France:Lyon`, see [Write your own filter](/en/custom-filters).

## An error in `urlQuery()`

Some mistakes are in your code, not in the client's URL: two filters with the same name, a comparison the type refuses in `operators(…)`, `compare` with `operators`, an empty separator, a type without conversion. The library refuses them when `urlQuery()` builds the declaration.

The application does not start, and the message names the faulty method. For example, with `bind("status")` written twice in `urlQuery()`:

```
IllegalStateException: orderRepository.urlQuery(): filter declared twice: status
```

See [What is checked at startup](/en/declare#what-is-checked-at-startup).

