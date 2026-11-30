# Validate what the client sends

Everything is checked when the URL is read (the argument of the controller, or `read(params)`), before the first SQL query.

| Case | Answer | Parameter at fault |
|---|---|---|
| filter, sort or relation not declared | 400 | the parameter (`UnknownParameterException`) |
| a comparison the type or `only(…)` does not allow (`filter[x][contains]` on a date) | 400 | `filter[x][comparison]` |
| a value that does not convert to the declared type (number, date) | 422 | `filter.{name}` (`InvalidFilterValueException`) |
| `[between]` without exactly two values, `[null]` other than `true` or `false` | 422 | `filter.{name}` |
| `InvalidFilterValueException` or a conversion error thrown inside a rule | 422 | `filter.{name}` |

- A date is read as `YYYY-MM-DD`, an instant as ISO 8601.
- A business rule on a value (a period of at most 31 days) is written in a rule, by throwing `InvalidFilterValueException`.
- Parameters that are not `filter[…]`, `include` or `sort` are none of the library's business: they belong to the route's request.
- Both exceptions extend `UrlQueryException`, which carries a `status()` (400 or 422) and the `parameter()` at fault, so the application can turn them into its own response.
