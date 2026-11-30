# Declare what the URL may ask

The declaration is built once, with `JpaUrlQuery.of(Entity.class)…build()`. It is immutable and shared by all requests. In Spring MVC, it lives on the repository (`urlQuery()`), in a method of the controller or in a bean, and the library finds it ([Spring MVC](/en/spring-mvc)); elsewhere, keep it in a field. For each request, the URL is checked against the declaration (`urlQuery.read(params)`) and gives a `JpaParsedQuery`: the reading of this request, with `where()` and `sort()`. The declaration does not read the database.

A declaration is three lists: `filterable(…)`, `sortable(…)` and `includable(…)`, each with as many entries as you want. An entry is built by one of two words, imported from `JpaEntries`:

- `property(name)` or `property(name, path)`: a field of the entity. The first argument is what the client writes in the URL. The second is the property in text, with dots through relations (`"customer.address.city"`); without it, the name is read as the property in camel case (`order_date` reads `orderDate`).
- `rule(name, rule)`: your own code, for what a field cannot say. The first argument is again the name in the URL.

A path is checked against the entity when the declaration is built: `"customer.adress.city"` is refused with « No property 'adress' found for type 'Customer'; Did you mean 'address' ».

## Filters

| Declaration | URL |
|---|---|
| `property("status")` | `filter[status]=SHIPPED` |
| `property("freight").only(GREATER_THAN)` | `filter[freight]=30`, `filter[freight][gt]=30` |
| `property("country", "customer.address.country")` | `filter[country]=France` |
| `property("customer", "customer.id").separator(";")` | `filter[customer]=ALFKI;BONAP` |
| `property("freight_over", "freight").compare(GREATER_THAN)` | `filter[freight_over]=30` |
| `rule("search", anyOf(contains("customer.companyName"), contains("employee.lastName")))` | `filter[search]=ha` |
| `rule("place", new PlaceRule())` | `filter[place]=France:Lyon` |
| `rule("shipped", spec(SHIPPED))` | `filter[shipped]=1` |

The name of the filter is the name in the URL, the first argument. Two filters with the same name are refused. A filter, a sort and a relation may share a name: `filter[customer]`, `sort=customer` and `include=customer` are three different things.

### The client chooses the comparison

`filter[x]=v` is an equality. The client writes the other comparisons between brackets, among those the type of the field allows:

| In the URL | Meaning | Text | Number, date, time | Enum, boolean, UUID |
|---|---|---|---|---|
| `filter[x]=v` or `[eq]` | equal | yes | yes | yes |
| `[ne]` | not equal | yes | yes | yes |
| `[in]` | one of (`a,b,c`) | yes | yes | yes |
| `[gt]`, `[gte]`, `[lt]`, `[lte]` | greater than, at least, less than, at most | no | yes | no |
| `[between]` | between two values (`10,50`) | no | yes | no |
| `[null]` | `true`: empty; `false`: not empty | yes | yes | yes |
| `[contains]`, `[starts]`, `[ends]` | contains, starts with, ends with (ignoring case) | yes | no | no |

A comparison the type does not allow, or that `only(…)` does not list, is a 400 on `filter[x][comparison]`. `only(…)` always keeps the equality. It must name comparisons the type allows: `only(CONTAINS)` on a number is refused when the declaration is built.

The options chain on the entry they follow: `property("customer", "customer.id").only(CONTAINS).separator(";")`. They apply to a filter only: a sort or a relation does not accept them.

### One comparison per name

`compare(…)` fixes the comparison of a filter: `property("freight_over", "freight").compare(GREATER_THAN)`, `property("company", "customer.companyName").compare(CONTAINS)`. The URL is then `filter[freight_over]=30` and `filter[company]=fruit`, with no brackets. The comparison is one of `IS`, `IS_NOT`, `GREATER_THAN`, `AT_LEAST`, `LESS_THAN`, `AT_MOST`, `CONTAINS`, `STARTS_WITH`, `ENDS_WITH`; `BETWEEN` and the others that need several values are refused. `compare(…)` cannot be combined with `only(…)` or `separator(…)`.

### Search on several fields

`anyOf(…)` joins its members with `or`, `allOf(…)` with `and`. The members are `eq`, `ne`, `gt`, `gte`, `lt`, `lte`, `contains`, `starts` and `ends`, each with the path of a field in text. The value of the URL goes to every member: `filter[search]=ha` looks for `ha` in the company name or in the last name of the employee.

### Your own rule

A rule of your own is a `JpaFilterRule<T>`: the door of the JPA module. Each database module has its own (a jOOQ module would have a `JooqFilterRule`).

- It receives the text of the URL and returns a Spring Data `Specification`, written in JPA: nothing is forbidden, and it is the way to use a `Specification` you already have. `spec(SHIPPED)` makes a rule from a constant `Specification`; `by(raw -> specification)` makes one from a lambda (the lambda needs `by`, which tells Java it is a `JpaFilterRule`). A rule is a class when it is worth a name: `new PlaceRule()` in the example.
- `JpaRules.anyOf(…)` and `JpaRules.allOf(…)` join rules with `or` and `and`: `rule("done", anyOf(spec(SHIPPED), spec(CANCELLED)))`.
- For a simple condition, `byCondition(…)` writes the rule with the words of the library (next section), with the conversion of the declaration: `rule("not_shipped", byCondition((raw, conversion) -> field(Order::getShippedDate).isEmpty()))`. A conversion error inside it is a 422 on `filter.not_shipped`. A lambda with two arguments always goes through `byCondition(…)`: written alone in `rule(…)`, Java cannot tell it from the rule of a relation.
- A rule only accepts the equality form: `filter[place][gt]=…` is a 400.

`FilterRule<T>`, the interface behind `anyOf(contains(…), contains(…))` and `byCondition(…)`, is what the library supplies. You do not need to write one.

## Values

- Several values: `filter[status]=SHIPPED,NEW`, or the parameter repeated (`filter[status]=SHIPPED&filter[status]=NEW`), or `filter[status][]=SHIPPED&filter[status][]=NEW`.
- The separator is a comma. `separator(";")` gives a field its own separator, so a value may contain a comma.
- An empty value (`filter[status]=`) is ignored. A comparison that does not split (`gt`, a rule…) keeps the last value of a repeated parameter. `contains`, `starts` and `ends` take several values: a row matches if any of them matches (`filter[city][contains]=ar,on`).
- A value is converted to the type of the property: `String`, `Integer`, `Long`, `Short`, `Byte`, `Double`, `Float`, `BigDecimal`, `BigInteger`, `Boolean` (`true` or `false`), `Character`, `UUID`, an enum (by name), and the ISO 8601 dates and times (`LocalDate`, `LocalTime`, `LocalDateTime`, `OffsetDateTime`, `ZonedDateTime`, `Instant`). A value that does not convert is a 422. Another type needs a `Conversion` given to the declaration with `.conversion(…)`.

## Write a condition

Inside `byCondition(…)`, `field(getter)` designates a field of the entity; compare it with the words of the table. A condition does not depend on any database: the module of the database translates it.

| Word | Example |
|---|---|
| `is`, `isNot`, `in` | `field(Order::getStatus).is(OrderStatus.SHIPPED)` |
| `greaterThan`, `lessThan`, `atLeast`, `atMost`, `between` | `field(Order::getOrderDate).atLeast(day)` |
| `contains`, `startsWith`, `endsWith` | `field(Customer::getCompanyName).startsWith("Ha")` |
| `isEmpty`, `isNotEmpty` | `field(Order::getShippedDate).isEmpty()` |
| `and`, `or` | `field(Order::getShippedDate).isEmpty().or(field(Order::getFreight).greaterThan(new BigDecimal("60")))` |

These words are those of the URL comparisons, and no more. What they do not say is written with a `JpaFilterRule`.

## Sorts

- `sortable(property("order_date"), property("freight"))`: in the URL, `sort=-order_date,freight` (the minus sign means descending). `property("company", "customer.companyName")` gives a name different from the path.
- `defaultSort("-order_date")` applies when `sort` is absent. `query.sort()` is a Spring `Sort`.
- A sort may go through relations to a single entity, not through a list: the declaration is refused.
- A sort of your own is a `JpaSortRule<T>`: `sortable(rule("name_length", (root, cb, ascending) -> …))` receives the root of the query, the `CriteriaBuilder` of JPA and the direction, and returns a JPA order. When such a sort is requested, the order is applied by `where()` and `query.sort()` is empty. The sorts of your own come before the ordinary ones, whatever their order in the URL.

## Relations

- `includable(property("customer"))`: in the URL, `include=customer`. The relation is loaded with the rows by `query.where()`, and not by the count query.
- `includable(property("details"))`: a relation to a list is loaded the same way, in the same query, and the page still holds the requested number of rows. Several lists are loaded together when they are `Set`s: Hibernate does not fetch two `List`s in one query.
- A path of several levels is a relation too: `includable(property("details_product", "details.product"))`. Paths that start alike share their joins.
- A filter on a relation and the loading of the same relation do not restrict each other: `filter[product]=Chai&include=details` keeps the orders that have a line for Chai, and loads all their lines.
- A relation of your own is a `JpaIncludeRule<T>`: `includable(rule("shipped_orders", SHIPPED_ORDERS))`, where `SHIPPED_ORDERS` is a variable of type `JpaIncludeRule<Customer>` whose lambda `(root, cb) -> …` receives the root and the `CriteriaBuilder`, and adds the fetch (the lambda needs a variable: written alone in `rule(…)`, Java cannot tell it from a filter rule). The query becomes `distinct`. A condition on the fetch join (`join.on(…)`) restricts the collection loaded in the entity: do not modify and save that entity. To keep the full collection untouched, map the restricted list as a relation of its own, for example with `@SQLRestriction("status = 'SHIPPED'")`, and declare it like any relation.
