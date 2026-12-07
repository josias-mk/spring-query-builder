# Exceptions: when the URL is rejected

When the client writes in the URL something your declaration does not allow, your controller is not called: a `QueryException` is thrown instead. Your error handler turns it into an HTTP response. There are two kinds of rejection:

- **400**: the client wrote a name, a comparison or a word your declaration does not have, or a badly written bracket. Example: `filter[debtor]=57`, when `debtor` is not declared.
- **422**: the name is declared, but the value cannot be read. Example: `filter[order_date]=yesterday`, when `order_date` is a date.

The examples come from the declaration of the [Filters](/en/filters#the-declaration-of-this-page) page. In this declaration, `status` is an enum (`NEW`, `SHIPPED`, `CANCELLED`), `order_date` and `shipped_date` are dates, `freight` is a decimal number and `city` is a text.

## The response the client receives

In your handler, `status()` gives the HTTP code (400 or 422) and `parameter()` gives the rejected parameter. The handler of [Getting started](/en/start-jpa#_6-answer-when-the-url-is-rejected) returns a Spring `ProblemDetail` response. For `filter[debtor]=57`:

```json
{"detail":"undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street","instance":"/orders","status":400,"title":"Bad Request","parameter":"filter[debtor]"}
```

A 400 is an `UnknownParameterException`, a 422 an `InvalidFilterValueException`. You can handle them apart.

## 400: what the declaration does not contain

The message of a 400 gives what is allowed, sorted, with the names the client writes in the URL (never the fields of the entity). It writes `allowed: none` when the declaration has nothing of this kind.

**A name the declaration does not have.** The declaration is the list of what the client may ask for: any other name is rejected.

| The client writes | The message |
|---|---|
| `filter[debtor]=57` | `undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, freight_over, order_date, search, shipped_date, status, street` |
| `sort=nope` | `undeclared parameter: sort=nope; allowed: order_date` |
| `include=nope` | `undeclared parameter: include=nope; allowed: customer` |
| `fields=garbage` | `undeclared parameter: fields=garbage; allowed: freight, id, order_date, shipped_date, status` |

With `sort=order_date,nope`, the whole URL is rejected: the message names `nope`. `fields` is rejected only if `declaration()` declares `selectables` ([Columns](/en/columns) page). Without `selectables`, `fields` has no effect: it is not rejected.

**A comparison the field does not accept.** The type of the field, `operators` or `compare` limits the allowed comparisons.

| The client writes | Why | The message |
|---|---|---|
| `filter[status][gt]=NEW` | an enum has no "greater than" | `undeclared parameter: filter[status][gt]; allowed: eq, in, ne, null` |
| `filter[freight][lt]=30` | `operators(GREATER_THAN)` removed `[lt]` | `undeclared parameter: filter[freight][lt]; allowed: eq, gt` |
| `filter[freight_over][gt]=30` | `compare(GREATER_THAN)` fixes the comparison: the client writes no brackets | `undeclared parameter: filter[freight_over][gt]; allowed: none` |

**A filter through a to-many relation.** A filter that goes through a to-many relation needs a word after the name: `[some]`, `[none]` or `[every]` ([Relations](/en/relations#filter-through-a-to-many-relation) page). With `bind("product", "details.product.name")`:

| The client writes | Why | The message |
|---|---|---|
| `filter[product]=Chai` | the word is missing | `undeclared parameter: filter[product]; allowed: every, none, some` |
| `filter[product][any]=Chai` | this word does not exist | `undeclared parameter: filter[product][any]; allowed: every, none, some` |
| `filter[status][some]=NEW` | `status` goes through no to-many relation | `undeclared parameter: filter[status][some]; allowed: none` |

**A badly written bracket.** `filter[customer`, `filter[]`, `filter[customer][eq][extra]`, `sort[]`, `include[]` and `fields[customer][x]` designate no allowed name. They are rejected. Otherwise the response would not be filtered, and the client would believe it is.

Unknown filters, sorts and relations can be ignored instead of rejected: see [Unknown parameters](/en/ignore-unknown). An unknown column in `fields` is always rejected.

## 422: a rejected value

The parameter of a 422 is written `filter.name`, for example `filter.order_date`. The message says why.

**The value does not have the form of the type of the field.** The client writes text in the URL. This text must have the form of the type of the field, otherwise it is rejected:

| The client writes | The type of the field | The message |
|---|---|---|
| `filter[order_date]=2026-7-1` | date: only `2026-07-01` is read | `unreadable value: 2026-7-1` |
| `filter[order_date]=2026-02-30` | date: this day does not exist | `unreadable value: 2026-02-30` |
| `filter[order_date]=2026-07-01T10:00:00` | date: an added time is rejected | `unreadable value: 2026-07-01T10:00:00` |
| `filter[freight][gt]=abc` | number | `unreadable value: abc` |
| `filter[status]=new` | enum: the exact name of the constant, capitals included | `unreadable value: new` |
| `filter[status]=LOST` | enum: `LOST` is not a constant | `unreadable value: LOST` |
| `filter[shipped_date][null]=maybe` | `[null]` reads a boolean: `true`, `1`, `yes`, `on`, or `false`, `0`, `no`, `off` | `unreadable value: maybe` |

For a `Double` or a `Float`, `NaN` and infinity are also rejected. Dates and times are read according to the type of the field, in ISO 8601 format: `LocalDate` `2026-07-01`, `LocalTime` `10:00:00`, `LocalDateTime` `2026-07-01T10:00:00` (no time zone), `Instant` `2026-07-01T10:00:00Z`, `OffsetDateTime` and `ZonedDateTime` with their offset, for example `2026-07-01T10:00:00+01:00`.

**The number of values does not suit the comparison.**

| The client writes | Why | The message |
|---|---|---|
| `filter[order_date][between]=2026-02-01` | `[between]` needs two values | `expected two values: from,to` |
| `filter[order_date][between]=2026-03-31,2026-02-01` | the smaller bound comes first | `expected from before to: 2026-03-31,2026-02-01` |
| `filter[freight][gt]=30&filter[freight][gt]=40` | `[gt]` compares to a single value | `expected one value` |
| `filter[city]=,` | no value is left between the separators | `no value between the separators` |

**A null character in the value.** `filter[city]=a%00b` is rejected with `a value cannot contain the NUL character`.

**A rule of your own.** A rule like "a period of 31 days at most" does not depend on the type of the field. You write it in a filter of your own, with `.validate(…)` or by throwing an `IllegalArgumentException`: the client receives a 422 with your message. See [Write your own filter](/en/custom-filters#validate-yourself-validate). A value rejected by a Hibernate filter (`hibernateFilter`) also gives a 422.

## What is not rejected

Only `filter[…]`, `sort`, `include`, `fields` and `fields[…]` are checked. The rest is not rejected:

- the other parameters: `page` and `size` are read by Spring Data with JPA, your code reads them with jOOQ; `foo=bar` is left to your controller;
- `filter=France`, without brackets: it is not a filter, and the response is not filtered;
- an empty value, `filter[status]=`: it filters nothing;
- an empty `sort=`.

## A fault in your code

A fault in `declaration()` itself, such as two filters with the same name, is neither a 400 nor a 422: the application refuses to start. See [What is checked at startup](/en/declare#what-is-checked-at-startup).
