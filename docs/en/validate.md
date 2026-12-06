# Errors 400 and 422

When the URL asks for something `urlQuery()` does not allow, the library rejects the call before any SQL query. Your controller method is not called. The client receives one of two errors:

- **400**: it asks for a name or a comparison that is not allowed.
- **422**: the name is allowed, but the value cannot be read.

Every response on this page comes from the code of the [Filters](/en/filters#the-declaration-of-this-page) page, with the error handler of [Getting started](/en/start-jpa#_6-answer-when-the-url-is-rejected).

## The format of the response

The library throws a `UrlQueryException`. It carries two pieces of information: `status()`, the HTTP status to send (400 or 422), and `parameter()`, the parameter at fault. The handler of [Getting started](/en/start-jpa#_6-answer-when-the-url-is-rejected) turns it into a response in Spring's `ProblemDetail` format. For example, for `filter[debtor]=57`:

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

The exception has two forms, which you may handle separately if you want: `UnknownParameterException` for a 400, `InvalidFilterValueException` for a 422.

## 400: what is not allowed

The message of a 400 gives the list of what is allowed, sorted. These are the URL names, never the entity fields. If your handler puts the message in the response, as the example's does, the client sees this list.

| The URL | The message |
|---|---|
| an unknown filter: `filter[debtor]=57` | `undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street` |
| a comparison the type refuses: `filter[status][gt]=NEW` | `undeclared parameter: filter[status][gt]; allowed: eq, in, ne, null` |
| a comparison removed by `operators`: `filter[freight][lt]=30` | `undeclared parameter: filter[freight][lt]; allowed: eq, gt` |
| an unknown sort: `sort=nope` | `undeclared parameter: sort=nope; allowed: order_date` |
| an unknown relation or computation: `include=nope` | `undeclared parameter: include=nope; allowed: customer` |

An unknown column is also a 400, when `urlQuery()` declares `selectables`. With the code of the [Columns](/en/columns) page, `fields=garbage` answers `undeclared parameter: fields=garbage; allowed: freight, id, order_date, shipped_date, status`. Without `selectables`, as in the code of the Filters page, the library leaves `fields` alone.

A misspelt name with brackets is also a 400, instead of being ignored: `filter[customer`, `filter[]`, `filter[customer][eq][extra]`, `sort[]`, `include[]`, `fields[customer][x]`. The tests of the library check each of these cases.

Unknown filters, sorts and relations may be ignored instead of rejected: see [Unknown parameters](/en/ignore-unknown). An unknown column is always rejected.

## 422: a value that cannot be read

The parameter at fault of a 422 is written `filter.name`, for example `filter.order_date`.

| The URL | The message |
|---|---|
| a badly written date: `filter[order_date]=2026-7-1` | `unreadable value: 2026-7-1` |
| a date that does not exist: `filter[order_date]=2026-02-30` | `unreadable value: 2026-02-30` |
| an unreadable number: `filter[freight][gt]=abc` | `unreadable value: abc` |
| a number that is not finite: `filter[freight]=NaN` | `unreadable value: NaN` |
| `[between]` without exactly two values: `filter[order_date][between]=2026-02-01` | `expected two values: from,to` |
| `[null]` with something other than a boolean: `filter[shipped_date][null]=maybe` | `unreadable value: maybe` |
| a one-value comparison, repeated: `filter[freight][gt]=30&filter[freight][gt]=40` | `expected one value` |
| only separators: `filter[city]=,` | `no value between the separators` |
| an unknown value of an enum: `filter[status]=LOST` | `unreadable value: LOST` |

A value that contains the null character is also a 422: the database would refuse it. The tests of the library check it.

A [business rule](#a-business-rule-on-a-value) in a filter of your own also gives a 422.

## Dates and times

Dates and times are written in ISO 8601:

- a date: `2026-07-01`;
- a date and a time without a time zone: `2026-07-01T10:00:00`;
- an instant, with its `Z` or its offset: `2026-07-01T10:00:00Z` or `2026-07-01T10:00:00+01:00`.

`2026-7-1`, `01/07/2026` and `2026-02-30` give a 422.

## A business rule on a value

A rule like "a period of 31 days at most" does not depend on the type of the field. You write it in a filter of your own, with `.validate(…)` or by throwing an `IllegalArgumentException`. The client receives a 422 with your message. See [Write your own filter](/en/custom-filters#validate-yourself-validate).

## Parameters the library does not read

The library reads only `filter[…]`, `sort`, `include`, `fields` and `fields[…]`. The other parameters are none of its business, and it does not reject them:

- `page` and `size` are read by Spring Data with JPA; with jOOQ, your code reads them;
- a parameter of your application, like `foo=bar`, is left to your controller;
- `filter=France`, without brackets, is not a filter of the library: it is left aside, and the response is not filtered.

## A mistake in your code

A mistake in `urlQuery()` itself, like two filters with the same name, is neither a 400 nor a 422: the application refuses to start. See [What is checked at startup](/en/declare#what-is-checked-at-startup).
