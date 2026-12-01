# Declare what the URL may ask

The declaration is built once, with `JpaUrlQuery.of(Entity.class)…build()`. It is immutable and shared by all requests. In Spring MVC, it lives on the repository (`urlQuery()`), in a method of the controller or in a bean, and the library finds it ([Spring MVC](/en/spring-mvc)); elsewhere, keep it in a field. For each request, the URL is checked against the declaration (`urlQuery.read(params)`) and gives a `JpaParsedQuery`: the reading of this request, with `where()` and `sort()`. The declaration does not read the database.

A declaration is three lists: `filterable(…)`, `sortable(…)` and `includable(…)`, each with as many entries as you want. An entry is built by one of two words, imported from `JpaEntries`:

- `property(name)` or `property(name, path)`: a field of the entity. The first argument is what the client writes in the URL. The second is the property in text, with dots through relations (`"customer.address.city"`); without it, the name is read as the property in camel case (`order_date` reads `orderDate`).
- `rule(name, rule)`: your own code, for what a field cannot say. The first argument is again the name in the URL.

A path is checked against the entity when the declaration is built: `"customer.adress.city"` is refused with « No property 'adress' found for type 'Customer'; Did you mean 'address' ».

That check reads the Java class. A field that exists in the class but is not saved in the database (`@Transient`, or a getter with no field) passes it, and fails at the first query. `validate(metamodel)` closes that gap: it asks JPA, for each path, whether every field of it is saved.

```java
JpaUrlQuery<Order> declaration = JpaUrlQuery.of(Order.class)…build();
declaration.validate(entityManagerFactory.getMetamodel());
```

The Spring MVC module calls it for you when a declaration is first used, if the application has one `EntityManagerFactory`. A field that is not saved is then refused with a message of the library: `filter note: 'note' is not a mapped attribute of Order`.

- **Checked:** the paths you write as text: `property("city", "customer.address.city")`, `contains("companyName")` and the other rules of the library, `count("details")` and the other values.
- **Not checked:** a condition you write as code (`spec(…)`, a lambda): the library cannot read inside it. An unknown field there is still refused at the first query, with the message of JPA.

## Filters

| Declaration | URL |
|---|---|
| `property("status")` | `filter[status]=SHIPPED` |
| `property("freight").operators(GREATER_THAN)` | `filter[freight]=30`, `filter[freight][gt]=30` |
| `property("country", "customer.address.country")` | `filter[country]=France` |
| `property("customer", "customer.id").separator(";")` | `filter[customer]=ALFKI;BONAP` |
| `property("freight_over", "freight").compare(GREATER_THAN)` | `filter[freight_over]=30` |
| `rule("search", anyMatch(contains("customer.companyName"), contains("employee.lastName")))` | `filter[search]=ha` |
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

A comparison the type does not allow, or that `operators(…)` does not list, is a 400 on `filter[x][comparison]`. `operators(…)` names the comparisons the client may write on this filter, and always keeps the equality. It must name comparisons the type allows: `operators(CONTAINS)` on a number is refused when the declaration is built. Without `operators(…)`, a filter accepts every comparison its type allows (the table above).

The options chain on the entry they follow: `property("customer", "customer.id").operators(CONTAINS).separator(";")`. They apply to a filter only: a sort or a relation does not accept them.

### One comparison per name

`compare(…)` fixes the comparison of a filter: `property("freight_over", "freight").compare(GREATER_THAN)`, `property("company", "customer.companyName").compare(CONTAINS)`. The URL is then `filter[freight_over]=30` and `filter[company]=fruit`, with no brackets. The comparison is one of `IS`, `IS_NOT`, `GREATER_THAN`, `AT_LEAST`, `LESS_THAN`, `AT_MOST`, `CONTAINS`, `STARTS_WITH`, `ENDS_WITH`; `BETWEEN` and the others that need several values are refused. `compare(…)` cannot be combined with `operators(…)` or `separator(…)`.

### Search on several fields

`anyMatch(…)` joins its members with `or`, `allMatch(…)` with `and`. The members are `eq`, `ne`, `gt`, `gte`, `lt`, `lte`, `contains`, `starts` and `ends`, each with the path of a field in text. The value of the URL goes to every member: `filter[search]=ha` looks for `ha` in the company name or in the last name of the employee.

### Your own rule

A rule of your own is a `JpaFilterRule<T>`: the door of the JPA module. Each database module has its own (a jOOQ module would have a `JooqFilterRule`).

- It receives the text of the URL and returns a Spring Data `Specification`, written in JPA: nothing is forbidden, and it is the way to use a `Specification` you already have. `spec(SHIPPED)` makes a rule from a constant `Specification`; `by(raw -> specification)` makes one from a lambda (the lambda needs `by`, which tells Java it is a `JpaFilterRule`). A rule is a class when it is worth a name: `new PlaceRule()` in the example.
- `JpaRules.anyMatch(…)` and `JpaRules.allMatch(…)` join rules with `or` and `and`: `rule("done", anyMatch(spec(SHIPPED), spec(CANCELLED)))`.
- For a simple condition, `byCondition(…)` writes the rule with the words of the library (next section), with the conversion of the declaration: `rule("not_shipped", byCondition((raw, conversion) -> field(Order::getShippedDate).isEmpty()))`. A conversion error inside it is a 422 on `filter.not_shipped`. A lambda with two arguments always goes through `byCondition(…)`: written alone in `rule(…)`, Java cannot tell it from the rule of a relation.
- A rule only accepts the equality form: `filter[place][gt]=…` is a 400.

`FilterRule<T>`, the interface behind `anyMatch(contains(…), contains(…))` and `byCondition(…)`, is what the library supplies. You do not need to write one.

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

## Choose the columns

`selectable(…)` lists the fields the client may ask for with `fields`. Its entries are built like the others: `property(name)` or `property(name, path)`.

```java
JpaUrlQuery.of(Order.class)
        .selectable(
                property("id"),
                property("order_date"),
                property("freight"),
                property("status"))
```

| In the URL | Meaning |
|---|---|
| `fields=id,freight` | only these two columns, in this order |
| `fields=customer` | 400: `undeclared parameter: fields=customer; allowed: freight, id, order_date, status` |
| no `fields` | `query.fields()` is empty: the application reads the whole entity as usual |

- A field is a basic attribute of the entity itself: text, number, boolean, date or time, enum, `UUID`, bytes. A relation, a list, an object, or a path through a relation (`customer.companyName`) is refused when the declaration is built. A relation is loaded with `include`.
- A field name declared twice, or a property that does not exist, is refused when the declaration is built.
- A declaration without `selectable(…)` leaves the `fields` parameter alone.
- `ignoreUnknownFilters()`, `ignoreUnknownSorts()` and `ignoreUnknownIncludes()` do not apply to fields: an unknown field is always a 400.
- The library reads no column itself. `query.fields()` gives the validated fields and `query.selections(root)` the JPA selections; [Execute](/en/execute#read-only-some-columns) shows the query.

### The columns of a relation

A relation asked by `include` can have its own list of columns. The first argument of `selectable` is the name of the relation, as declared in `includable(…)`; the entries are fields of the related entity.

```java
JpaUrlQuery.of(Order.class)
        .includable(property("customer"))
        .selectable(
                property("id"),
                property("freight"))
        .selectable("customer",
                property("id"),
                property("company_name", "companyName"))
```

| In the URL | Meaning |
|---|---|
| `include=customer&fields=id,freight&fields[customer]=id,company_name` | `id` and `freight` of the order, `id` and `company_name` of its customer, in one query |
| `include=customer&fields[customer]=id` | no `fields`: the order reads every field declared in `selectable(…)`, plus the customer's `id` |
| `fields[customer]=id` | no `include=customer`: checked, then left out |
| `include=customer&fields[customer]=garbage` | 400: `undeclared parameter: fields[customer]=garbage; allowed: company_name, id` |
| `fields[details]=quantity` | 400: `undeclared parameter: fields[details]; allowed: customer` |

- The relation has one name in the URL, the one of `include`: `include=customer` and `fields[customer]`.
- Only a relation to a single entity can have columns, through one level or several (`property("manager", "employee.manager")`). A relation to a list, a relation of your own, or a name that is not in `includable(…)` is refused when the declaration is built: a list would repeat the rows of the order.
- The fields of a relation follow the same rules as the others: basic attributes of the related entity, no path, no duplicate. The order of `selectable` and `includable` does not matter.
- `include=customer` alone adds no column: the columns of a relation are read only when `fields[customer]` asks for them.
- In the result, the columns of a relation are named `relation.field`, for example `customer.company_name`.

## Compute values

A value is a number computed in SQL and added to each row: how many lines an order has, the sum of their quantities, the highest price. It is declared in `includable(…)` as a rule, `rule(name, function(path))`, with the functions of `JpaValueRules`: `count`, `sum`, `min`, `max`, `avg` and `exists`. The client asks for it with `include`, like a relation.

```java
JpaUrlQuery.of(Order.class)
        .includable(
                property("details"),
                rule("details_count", JpaValueRules.count("details")),
                rule("quantity_total", JpaValueRules.sum("details.quantity")),
                rule("max_price", JpaValueRules.max("details.unitPrice")),
                rule("has_big_line", JpaValueRules.exists("details").where(BIG_LINE)))
```

| In the URL | Meaning |
|---|---|
| `include=details_count` | the number of lines of each order |
| `include=details,details_count` | the lines are loaded (entity query) and the value is asked |
| `include=nope` | 400: `undeclared parameter: include=nope; allowed: details, details_count, has_big_line, max_price, quantity_total` |

- The path goes through relations, to a list or to a single entity, at any depth: `sum("subordinates.orders.details.quantity")`. `count` ends on a relation or on a collection of values (`count("tags")`); `sum` and `avg` end on a number; `min` and `max` end on a number, a date or a text (`min("customer.companyName")`).
- The path must cross a relation: `max("orderDate")` on an order is refused when the declaration is built (`max needs a path through a relation: orderDate`), like `sum("details")` (`sum needs an attribute, not a relation: details`), `sum("customer.companyName")` (`sum needs a number: customer.companyName`) and a path that does not exist (the usual `No property … found for type …`).
- `.where(condition)` counts only the rows that match. The condition is a `PredicateSpecification<OrderDetail>` of Spring Data, written with the root of the rows counted: `(line, cb) -> cb.greaterThanOrEqualTo(line.<Integer>get("quantity"), 10)`. It can test the kind of an entity of an inheritance tree: `product.type()`. `where` returns a new rule: the one it was called on does not change.
- On an empty set, `count` is 0 and `exists` is false; `sum`, `min`, `max` and `avg` are `null`.
- A value and a relation cannot share a name (`include declared twice: details`). An `includable` that ends on an attribute (`property("name", "customer.companyName")`) is refused: `an include must be a relation: name`.
- A value is not a column and loads nothing. The library computes nothing itself: `query.valueSelections(root, cq, cb)` gives the JPA selections and [Execute](/en/execute#add-computed-values) shows the query.
- A value counts every row of the database: a filter of the Hibernate session (`@Filter`) does not restrict it.
- In a Spring Data repository, `count` and `exists` are methods of the interface and hide the ones of a static import: write `JpaValueRules.count(…)`, as above.

### Your own value

A value of your own is a `JpaValueRule<T>`: a lambda `(root, context) -> expression` that returns any JPA expression. `context.builder()` is the `CriteriaBuilder` and `context.query()` the query, for a subquery of your own. The lambda needs a variable: written alone in `rule(…)`, Java cannot tell it from a filter rule or a relation of your own.

```java
JpaValueRule<Order> state = (order, context) -> context.builder().<String>selectCase()
        .when(context.builder().isNull(order.get("shippedDate")), "open")
        .otherwise("shipped");

JpaUrlQuery.of(Order.class).includable(rule("state", state))
```

### The values of a relation

The second form of `includable` takes the name of a relation, as declared in `includable(property(…))`, and the values of each item of it:

```java
JpaUrlQuery.of(Customer.class)
        .includable(property("orders"))
        .includable("orders",
                rule("details_count", JpaValueRules.count("details")),
                rule("max_price", JpaValueRules.max("details.unitPrice")))
```

In the URL the name is the relation and the value: `include=orders,orders.details_count,orders.max_price`. A value of the root and a value of a relation can have the same name.

- The relation is a relation to a list or to a single entity. A relation that is not declared (`values of an undeclared relation: orders`) or that is of your own (`values of a relation of your own: shipped_orders`) is refused when the declaration is built. An entry that is not a value is refused at once (`only values can be declared under a relation: orders`).
- A value of a relation that is not in the same `include` is validated and ignored, like `fields[customer]` without `include=customer`.
- An unknown value is a 400 that lists every name: `undeclared parameter: include=orders.nope; allowed: orders, orders.details_count, orders.max_price, shipped_orders`.
- The values of the items are read by the application in a second query ([Execute](/en/execute#the-values-of-the-items-of-a-relation)): `query.relationValues()` and `query.valueSelections(relation, root, cq, cb)`.

## Ignore what is not declared

By default, a filter, a sort or a relation that the declaration does not list is a 400. A declaration can skip them instead, one kind at a time:

```java
JpaUrlQuery.of(Order.class)
        .filterable(property("status"))
        .sortable(property("order_date"))
        .includable(property("customer"))
        .defaultSort("-order_date")
        .ignoreUnknownFilters()
        .ignoreUnknownSorts()
        .ignoreUnknownIncludes()
        .build();
```

| In the URL | By default | With the option |
|---|---|---|
| `filter[old_field]=1` | 400 | skipped: no condition is added |
| `sort=garbage` | 400 | skipped: `defaultSort` applies |
| `include=garbage` | 400 | skipped: nothing is loaded for it |

- Each option skips only its own kind: with `ignoreUnknownFilters()` alone, `sort=garbage` is still a 400.
- A filter that is declared is still checked: `filter[order_date]=not-a-date` is a 422, and a comparison it does not allow is a 400.
- In `sort=freight,garbage`, the known sort applies and the unknown one is skipped. `defaultSort` applies only when no valid sort remains.
