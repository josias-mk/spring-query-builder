# Validate what the client sends

Everything is checked when the URL is read (the argument of the controller, or `read(params)`), before the first SQL query.

| Case | Answer | Parameter at fault |
|---|---|---|
| filter, sort, relation, computation (`include=details_count`, `include=orders.details_count`) or field (`fields`, `fields[relation]`) not declared | 400 | the parameter (`UnknownParameterException`) |
| a comparison the type or `operators(…)` does not allow (`filter[x][contains]` on a date) | 400 | `filter[x][comparison]` |
| a value that does not convert to the declared type (number, date) | 422 | `filter.{name}` (`InvalidFilterValueException`) |
| `[between]` without exactly two values, `[null]` other than `true` or `false` | 422 | `filter.{name}` |
| an `IllegalArgumentException` or a `.validate(…)` that fails in a filter of your own | 422 | `filter.{name}` |

- A filter, a sort or a relation that is not declared is a 400 unless the declaration says otherwise: [`ignoreUnknownFilters()`, `ignoreUnknownSorts()` and `ignoreUnknownIncludes()`](/en/declare#ignore-what-is-not-declared) skip it and the rest of the URL applies.
- The message of an undeclared parameter lists what the declaration allows, sorted: `undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, order_date, place, search, shipped, shipped_date, status`. They are the names of the URL, not the paths of the entity. If your handler puts the message in the answer, as the example does in `detail`, the client sees these names.
- A date is read as `YYYY-MM-DD`, an instant as ISO 8601.
- A business rule on a value (a period of at most 31 days) is written with `.validate(…)` on a filter of your own, or in its class by throwing `IllegalArgumentException`: a 422 with your message.
- Parameters that are not `filter[…]`, `include` or `sort` are none of the library's business: they belong to the route's request.
- Both exceptions extend `UrlQueryException`, which carries a `status()` (400 or 422) and the `parameter()` at fault, so the application can turn them into its own response.
