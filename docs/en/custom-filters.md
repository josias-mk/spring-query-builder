# Write your own filter: `custom`

Some filters do not compare a single field. A client wants the orders of the customers in Lyon, France, and writes it as a single value:

```
GET /orders?filter[place]=France:Lyon
```

`bind` cannot split `France:Lyon` in two. So you write the filter yourself with `custom(name, …)`. The API returns orders 7, 8 and 9.

The text of the URL goes through three steps, and you may write each one:

```
filter[place]=France:Lyon
   │ 1. convert     the text becomes a value         Place("France", "Lyon")
   │ 2. validate    is the value accepted?           otherwise a 422 error
   ▼ 3. condition   what to keep                     a condition (Specification with JPA, Condition with jOOQ)
```

## A filter in one line: a function

The shortest form is a function that receives the value, already converted, and returns the condition. The type of the value is written in the function: `(LocalDate date) -> …`. The library reads this type and converts the text of the URL before calling the function.

- `filter[ordered_from]=2026-07-01` returns the orders of 1 July 2026 or later: 11 and 12. The condition compares the `orderDate` field with the date.
- `filter[shipped]=true` returns the 8 shipped orders, `filter[shipped]=false` the 4 others. The text is converted to a `Boolean`, and the function chooses the condition.

The conversion follows the same rules as for a field (see [value types](/en/filters#value-types)). `filter[ordered_from]=yesterday` answers with a 422 error: `unreadable value: yesterday`.

If you do not write the type, `value -> …`, the library does not know what to convert to. It is an [error in `urlQuery()`](/en/declare#what-is-checked-at-startup): `filter shipped: the type of the value is unknown: write it in the lambda, (LocalDate date) -> …, or give convert(…)`.

A filter of your own has no comparison in brackets: `filter[ordered_from][gt]=2026-07-01` is rejected with a 400 error. It expects one value: a repeated `filter[ordered_from]` is rejected with a 422 error, `expected one value`.

## Convert yourself: `convert`

`.convert(…)` replaces the conversion with yours. It helps when the text of the URL cannot be read directly into the wanted type.

Example: a browser often sends a date with `toISOString()`, which writes an instant in universal time: `2026-06-11T23:30:00Z`. In Paris, it is already 1:30 on 12 June. The `ordered_from_instant` filter converts the instant into a day in Paris:

- `filter[ordered_from_instant]=2026-06-11T23:30:00Z` reads 12 June and returns orders 11 and 12. Order 10, of 11 June, is not returned.
- `filter[ordered_from_instant]=2026-06-11`, without a time, cannot be read as an instant: 422 error, `unreadable value: 2026-06-11`.

## Validate yourself: `validate`

`.validate(rule, message)` rejects a value that does not meet the rule, with a 422 error and your message. The `ordered_from_past` filter rejects a date in the future: `filter[ordered_from_past]=2999-01-01` answers `the date is in the future`.

You may chain several `validate`. They run in order, and the first that fails gives its message.

## The code, depending on your tool

The condition your filter returns depends on your tool: a `Specification` with JPA, a `Condition` with jOOQ. The complete code of these filters, a filter written as a class, and what is specific to each tool are in [Your own filter with JPA](/en/custom-filters-jpa) and [Your own filter with jOOQ](/en/custom-filters-jooq). A filter written for JPA does not compile in a jOOQ declaration, and the other way round neither.

