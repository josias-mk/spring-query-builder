# Declare what the URL may ask

The declaration is built once, with `JpaUrlQuery.of(Entity.class)…build()`. It is immutable and shared by all requests. In Spring MVC, it lives on the repository (`urlQuery()`), in a method of the controller or in a bean, and the library finds it ([Spring MVC](/en/spring-mvc)); elsewhere, keep it in a field. For each request, the URL is checked against the declaration (`urlQuery.read(params)`) and gives a `JpaParsedQuery`: the reading of this request, with `where()` and `sort()`. The declaration does not read the database.

A declaration is made of lists: `filterable(…)`, `sortable(…)`, `includable(…)` and `selectable(…)`, each with as many items as you want. The words that build an item are imported from `JpaUrlQuery`:

- `bind(name)` or `bind(name, path)`: binds a name of the URL to a field of the entity; the list says what the client may do with it. The first argument is what the client writes in the URL. The second is the field in text, with dots through relations (`"customer.address.city"`); without it, the name is read as the field in camel case (`order_date` reads `orderDate`).
- `anyMatch(…)`, `allMatch(…)`: a search on several fields (filters).
- `includable.count(…)`, `includable.sum(…)` and the other computations (relations).
- `custom(name, …)`: your own code. The first argument is again the name in the URL.

Each list accepts only the items that make sense in it: Java refuses `includable.count(…)` in `selectable(…)`, or `.operators(…)` in `sortable(…)`.

A path is checked against the entity when the declaration is built: `"customer.adress.city"` is refused with « No property 'adress' found for type 'Customer'; Did you mean 'address' ».

That check reads the Java class. A field that exists in the class but is not saved in the database (`@Transient`, or a getter with no field) passes it, and fails at the first query. `validate(metamodel)` closes that gap: it asks JPA, for each path, whether every field of it is saved.

```java
JpaUrlQuery<Order> declaration = JpaUrlQuery.of(Order.class)…build();
declaration.validate(entityManagerFactory.getMetamodel());
```

The Spring MVC module calls it for you when a declaration is first used, if the application has one `EntityManagerFactory`. A field that is not saved is then refused with a message of the library: `filter note: 'note' is not a mapped attribute of Order`.

- **Checked:** the paths you write as text: `bind("city", "customer.address.city")`, `contains("companyName")` and the other members of a search, `includable.count("details_count", "details")` and the other computations.
- **Not checked:** a condition you write as code (`custom(…)`): the library cannot read inside it. An unknown field there is still refused at the first query, with the message of JPA.

## Filters

| Declaration | URL |
|---|---|
| `bind("status")` | `filter[status]=SHIPPED` |
| `bind("freight").operators(GREATER_THAN)` | `filter[freight]=30`, `filter[freight][gt]=30` |
| `bind("country", "customer.address.country")` | `filter[country]=France` |
| `bind("customer", "customer.id").separator(";")` | `filter[customer]=ALFKI;BONAP` |
| `bind("freight_over", "freight").compare(GREATER_THAN)` | `filter[freight_over]=30` |
| `anyMatch("search", contains("customer.companyName"), contains("employee.lastName"))` | `filter[search]=ha` |
| `custom("place", new PlaceFilter())` | `filter[place]=France:Lyon` |
| `custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped))` | `filter[shipped]=true` |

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

The options chain on the item they follow: `bind("customer", "customer.id").operators(CONTAINS).separator(";")`. They apply to a filter only: a sort or a relation does not accept them.

### One comparison per name

`compare(…)` fixes the comparison of a filter: `bind("freight_over", "freight").compare(GREATER_THAN)`, `bind("company", "customer.companyName").compare(CONTAINS)`. The URL is then `filter[freight_over]=30` and `filter[company]=fruit`, with no brackets. The comparison is one of `IS`, `IS_NOT`, `GREATER_THAN`, `AT_LEAST`, `LESS_THAN`, `AT_MOST`, `CONTAINS`, `STARTS_WITH`, `ENDS_WITH`; `BETWEEN` and the others that need several values are refused. `compare(…)` cannot be combined with `operators(…)` or `separator(…)`.

### Search on several fields

`anyMatch(name, …)` joins its members with `or`, `allMatch(name, …)` with `and`. The members, imported from `FilterRules`, are `eq`, `ne`, `gt`, `gte`, `lt`, `lte`, `contains`, `starts` and `ends`, each with the path of a field in text. The value of the URL goes to every member: `filter[search]=ha` looks for `ha` in the company name or in the last name of the employee.

### Your own filter

`custom(name, …)` runs your code. It goes through three steps, each of which you may write:

```
filter[ordered_from]=2026-07-01
   │ 1. convert    text → value          by the type of the value, or your convert(…)
   │ 2. validate   is the value accepted? your validate(…), or a 422
   ▼ 3. condition  a Spring Data Specification, written in JPA
```

**As a lambda**, write the type of the value: the library reads it and converts the text to it.

```java
custom("ordered_from", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped))
custom("status_is", (OrderStatus status) -> (order, query, cb) -> cb.equal(order.get("status"), status))
```

- The conversion is the one of the declaration (the table of [Values](#values)). A value that does not convert is a 422: `unreadable value: yesterday`.
- `.convert(…)` replaces it, for a text the type cannot read. A date sent by `toISOString()` in a browser is an instant in UTC, `2026-05-31T23:30:00Z`; its day depends on the time zone of the user, which only you know:

  ```java
  custom("ordered_from", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
          .convert(raw -> Instant.parse(raw).atZone(ZoneId.of("Europe/Paris")).toLocalDate())
  ```
- `.validate(rule, message)` refuses a value with a 422 and your message. Several `validate` run in order; the first that fails gives its message.

  ```java
  custom("ordered_from", (LocalDate date) -> …)
          .validate(date -> !date.isAfter(LocalDate.now()), "the date is in the future")
  ```
- A lambda without the type of its value (`value -> …`) is refused when the declaration is built: `filter shipped: the type of the value is unknown: write it in the lambda, (LocalDate date) -> …, or give convert(…)`. With a `convert(…)`, it is accepted.

**As a class**, implement `JpaFilterQuery<Entity, Value>`. Only `condition` is required; `convert` and `validate` are yours if you need them. Without `convert`, the text is converted to the type you named.

```java
final class PlaceFilter implements JpaFilterQuery<Order, PlaceFilter.Place> {

    record Place(String country, String city) {}

    @Override
    public Place convert(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
        return new Place(parts[0], parts[1]);
    }

    @Override
    public void validate(Place place) {
        if (place.country().isBlank() || place.city().isBlank()) {
            throw new IllegalArgumentException("expected country:city, for example France:Lyon");
        }
    }

    @Override
    public Specification<Order> condition(Place place) {
        return (order, query, cb) -> cb.and(
                cb.equal(order.get("customer").get("address").get("country"), place.country()),
                cb.equal(order.get("customer").get("address").get("city"), place.city()));
    }
}
```

`custom("place", new PlaceFilter())` then answers `filter[place]=France:Lyon`, and `filter[place]=Lyon` is a 422 with the message of the class.

- An `IllegalArgumentException` thrown by `convert` or `validate` is a 422 with its message; another exception of the conversion is a 422 `unreadable value: …`.
- A filter of your own only accepts the equality form: `filter[place][gt]=…` is a 400.

### A Hibernate filter of the entity

When the entity already carries a Hibernate `@Filter`, `hibernateFilter(name, filterName)` lets the URL turn it on, with the value of the URL. No condition and no conversion to write: both are on the entity.

```java
@FilterDef(name = "minFreight", parameters = @ParamDef(name = "min", type = BigDecimal.class))
@Filter(name = "minFreight", condition = "freight >= :min")
public class Order {
```

```java
.filterable(hibernateFilter("min_freight", "minFreight"))
```

A Hibernate filter belongs to the session, not to one query. The application runs its reading inside `query.withHibernateFilters(…)`, in a transaction: the library turns the filter on, runs the reading, and turns it off, even when the reading fails.

```java
@Transactional(readOnly = true)
@GetMapping("/orders")
Page<OrderResponse> index(JpaParsedQuery<Order> query, Pageable pageable) {
    PageRequest page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
    return query.withHibernateFilters(
            entityManager, () -> orders.findAll(query.where(), page).map(OrderResponse::from));
}
```

`filter[min_freight]=20` keeps the orders with a freight of 20 or more; the next request is not filtered.

- **Everything read inside is filtered**, not only the main list: the total of the page, the loaded relations, a second query. Map the answer inside, as above.
- **A query built with the Criteria API** calls `query.where().toPredicate(…)`: that call goes inside too.
- **Nothing is left unfiltered silently.** Using `where()` outside `withHibernateFilters`, or without a transaction, is an `IllegalStateException`. Hibernate ignores a filter turned on outside a transaction, which is why the library requires one.
- The value is converted to the type of the parameter of the filter. A value that does not convert is a 422 on `filter.min_freight`, raised when the reading starts.
- The Hibernate filter must have exactly one parameter. A filter the application has already turned on is never changed by the URL: it is an `IllegalStateException`.
- Only the equality form exists: `filter[min_freight][gt]=20` is a 400. Without the parameter, or with an empty value, nothing is turned on and no transaction is needed.
- A list loaded with a page while its collection carries a `@Filter` is refused by Hibernate (`UnsupportedOperationException`).
- The JPA module does not bring Hibernate: an application that declares `hibernateFilter` already has it.

## Values

- Several values: `filter[status]=SHIPPED,NEW`, or the parameter repeated (`filter[status]=SHIPPED&filter[status]=NEW`), or `filter[status][]=SHIPPED&filter[status][]=NEW`.
- The separator is a comma. `separator(";")` gives a field its own separator, so a value may contain a comma. `noSeparator()` keeps the value whole: with it, `filter[customer]=ALFKI,BONAP` looks for one customer named `ALFKI,BONAP`. An empty separator, `separator("")`, is refused when the declaration is built.
- An empty value (`filter[status]=`) is ignored. A comparison that does not split (`gt`, a filter of your own…) keeps the last value of a repeated parameter. `contains`, `starts` and `ends` take several values: a row matches if any of them matches (`filter[city][contains]=ar,on`).
- A value is converted to the type of the field: `String`, `Integer`, `Long`, `Short`, `Byte`, `Double`, `Float`, `BigDecimal`, `BigInteger`, `Boolean` (`true`, `1`, `yes`, `on` and `false`, `0`, `no`, `off`, whatever the case), `Character`, `UUID`, an enum (by name), and the ISO 8601 dates and times (`LocalDate`, `LocalTime`, `LocalDateTime`, `OffsetDateTime`, `ZonedDateTime`, `Instant`). A value that does not convert is a 422. Another type needs a `Conversion` given to the declaration with `.conversion(…)`.

## Write a condition

A condition can also be written with the words of the library, which do not depend on any database: the module of the database translates it. Such a filter is declared with `UrlQuery.custom(name, (raw, conversion) -> condition)`, where `raw` is the text of the URL and `conversion` the conversion of the declaration; `field(getter)` designates a field of the entity.

```java
UrlQuery.custom("not_shipped", (raw, conversion) -> field(Order::getShippedDate).isEmpty())
```

| Word | Example |
|---|---|
| `is`, `isNot`, `in` | `field(Order::getStatus).is(OrderStatus.SHIPPED)` |
| `greaterThan`, `lessThan`, `atLeast`, `atMost`, `between` | `field(Order::getOrderDate).atLeast(day)` |
| `contains`, `startsWith`, `endsWith` | `field(Customer::getCompanyName).startsWith("Ha")` |
| `isEmpty`, `isNotEmpty` | `field(Order::getShippedDate).isEmpty()` |
| `and`, `or` | `field(Order::getShippedDate).isEmpty().or(field(Order::getFreight).greaterThan(new BigDecimal("60")))` |

These words are those of the URL comparisons, and no more. What they do not say is written with `custom(…)` and a `Specification`.

## Sorts

- `sortable(bind("order_date"), bind("freight"))`: in the URL, `sort=-order_date,freight` (the minus sign means descending). `bind("company", "customer.companyName")` gives a name different from the path.
- `defaultSort("-order_date")` applies when `sort` is absent. `query.sort()` is a Spring `Sort`.
- A sort may go through relations to a single entity, not through a list: the declaration is refused.
- A sort of your own is a `JpaSortQuery<T>`: `sortable(custom("name_length", (root, cb, ascending) -> …))` receives the root of the query, the `CriteriaBuilder` of JPA and the direction, and returns a JPA order. When such a sort is requested, the order is applied by `where()` and `query.sort()` is empty. The sorts of your own come before the ordinary ones, whatever their order in the URL. Two sorts with the same name are refused when the declaration is built: `sort declared twice: name_length`.

## Relations

- `includable(bind("customer"))`: in the URL, `include=customer`. The relation is loaded with the rows by `query.where()`, and not by the count query.
- `includable(bind("details"))`: a relation to a list is loaded the same way, in the same query, and the page still holds the requested number of rows. Several lists are loaded together when they are `Set`s: Hibernate does not fetch two `List`s in one query.
- A path of several levels is a relation too: `includable(bind("details_product", "details.product"))`. Paths that start alike share their joins.
- A filter on a relation and the loading of the same relation do not restrict each other: `filter[product]=Chai&include=details` keeps the orders that have a line for Chai, and loads all their lines.
- A relation of your own is a `JpaIncludeQuery<T>`: `includable(custom("shipped_orders", shippedOrders))`, where `shippedOrders` is a variable of type `JpaIncludeQuery<Customer>` whose lambda `(root, cb) -> …` receives the root and the `CriteriaBuilder`, and adds the fetch. The query becomes `distinct`. A condition on the fetch join (`join.on(…)`) restricts the collection loaded in the entity: do not modify and save that entity. To keep the full collection untouched, map the restricted list as a relation of its own, for example with `@SQLRestriction("status = 'SHIPPED'")`, and declare it like any relation.

## Choose the columns

`selectable(…)` lists the fields the client may ask for with `fields`. Its items are built like the others: `bind(name)` or `bind(name, path)`.

```java
JpaUrlQuery.of(Order.class)
        .selectable(
                bind("id"),
                bind("order_date"),
                bind("freight"),
                bind("status"))
```

| In the URL | Meaning |
|---|---|
| `fields=id,freight` | only these two columns, in this order |
| `fields=customer` | 400: `undeclared parameter: fields=customer; allowed: freight, id, order_date, status` |
| no `fields` | `query.fields()` is empty: the application reads the whole entity as usual |

- A field is a basic attribute of the entity itself: text, number, boolean, date or time, enum, `UUID`, bytes. A relation, a list, an object, or a path through a relation (`customer.companyName`) is refused when the declaration is built. A relation is loaded with `include`.
- A field name declared twice, or a field that does not exist, is refused when the declaration is built.
- A declaration without `selectable(…)` leaves the `fields` parameter alone.
- `ignoreUnknownFilters()`, `ignoreUnknownSorts()` and `ignoreUnknownIncludes()` do not apply to fields: an unknown field is always a 400.
- The library reads no column itself. `query.fields()` gives the validated fields and `query.selections(root)` the JPA selections; [Execute](/en/execute#read-only-some-columns) shows the query.

### The columns of a relation

A relation asked by `include` can have its own list of columns. The first argument of `selectable` is the name of the relation, as declared in `includable(…)`; the items are fields of the related entity.

```java
JpaUrlQuery.of(Order.class)
        .includable(bind("customer"))
        .selectable(
                bind("id"),
                bind("freight"))
        .selectable("customer",
                bind("id"),
                bind("company_name", "companyName"))
```

| In the URL | Meaning |
|---|---|
| `include=customer&fields=id,freight&fields[customer]=id,company_name` | `id` and `freight` of the order, `id` and `company_name` of its customer, in one query |
| `include=customer&fields[customer]=id` | no `fields`: the order reads every field declared in `selectable(…)`, plus the customer's `id` |
| `fields[customer]=id` | no `include=customer`: checked, then left out |
| `include=customer&fields[customer]=garbage` | 400: `undeclared parameter: fields[customer]=garbage; allowed: company_name, id` |
| `fields[details]=quantity` | 400: `undeclared parameter: fields[details]; allowed: customer` |

- The relation has one name in the URL, the one of `include`: `include=customer` and `fields[customer]`.
- Only a relation to a single entity can have columns, through one level or several (`bind("manager", "employee.manager")`). A relation to a list, a relation of your own, or a name that is not in `includable(…)` is refused when the declaration is built: a list would repeat the rows of the order.
- The fields of a relation follow the same rules as the others: basic attributes of the related entity, no path, no duplicate. The order of `selectable` and `includable` does not matter.
- `include=customer` alone adds no column: the columns of a relation are read only when `fields[customer]` asks for them.
- In the result, the columns of a relation are named `relation.field`, for example `customer.company_name`.

## Computations

A computation is a number computed in SQL and added to each row: how many lines an order has, the sum of their quantities, the highest price. It is declared in `includable(…)` with `includable.count`, `includable.sum`, `includable.min`, `includable.max`, `includable.avg` or `includable.exists`, each with the name in the URL and the path. The client asks for it with `include`, like a relation.

```java
JpaUrlQuery.of(Order.class)
        .includable(
                bind("details"),
                includable.count("details_count", "details"),
                includable.sum("quantity_total", "details.quantity"),
                includable.max("max_price", "details.unitPrice"),
                includable.exists("has_big_line", "details").where(BIG_LINE))
```

| In the URL | Meaning |
|---|---|
| `include=details_count` | the number of lines of each order |
| `include=details,details_count` | the lines are loaded (entity query) and the computation is asked |
| `include=nope` | 400: `undeclared parameter: include=nope; allowed: details, details_count, has_big_line, max_price, quantity_total` |

- The path goes through relations, to a list or to a single entity, at any depth: `includable.sum("quantity_total", "subordinates.orders.details.quantity")`. `count` ends on a relation or on a collection of values (`includable.count("tag_count", "tags")`); `sum` and `avg` end on a number; `min` and `max` end on a number, a date or a text (`includable.min("first_company", "customer.companyName")`).
- The path must cross a relation: `includable.max("last", "orderDate")` on an order is refused when the declaration is built (`max needs a path through a relation: orderDate`), like a sum of a relation (`sum needs an attribute, not a relation: details`), a sum of a text (`sum needs a number: customer.companyName`) and a path that does not exist (the usual `No property … found for type …`).
- `.where(condition)` counts only the rows that match. The condition is a `PredicateSpecification<OrderDetail>` of Spring Data, written with the root of the rows counted: `(line, cb) -> cb.greaterThanOrEqualTo(line.<Integer>get("quantity"), 10)`. It can test the kind of an entity of an inheritance tree: `product.type()`. `where` returns a new computation: the one it was called on does not change.
- On an empty set, `count` is 0 and `exists` is false; `sum`, `min`, `max` and `avg` are `null`.
- A computation and a relation cannot share a name (`include declared twice: details`). An `includable` that ends on an attribute (`bind("name", "customer.companyName")`) is refused: `an include must be a relation: name`.
- A computation is not a column and loads nothing. The library computes nothing itself: `query.computedSelections(root, cq, cb)` gives the JPA selections and [Execute](/en/execute#add-computations) shows the query.
- A filter of the Hibernate session (`@Filter`) set on the relation restricts the computation too.

### Your own computation

A computation of your own is a `JpaComputedQuery<T>`: a lambda `(root, context) -> expression` that returns any JPA expression. `context.builder()` is the `CriteriaBuilder` and `context.query()` the query, for a subquery of your own.

```java
JpaComputedQuery<Order> state = (order, context) -> context.builder().<String>selectCase()
        .when(context.builder().isNull(order.get("shippedDate")), "open")
        .otherwise("shipped");

JpaUrlQuery.of(Order.class).includable(includable.custom("state", state))
```

### The computations of a relation

The second form of `includable` takes the name of a relation, as declared in `includable(bind(…))`, and the computations of each item of it:

```java
JpaUrlQuery.of(Customer.class)
        .includable(bind("orders"))
        .includable("orders",
                includable.count("details_count", "details"),
                includable.max("max_price", "details.unitPrice"))
```

In the URL the name is the relation and the computation: `include=orders,orders.details_count,orders.max_price`. A computation of the root and a computation of a relation can have the same name.

- The relation is a relation to a list or to a single entity. A relation that is not declared (`computations of an undeclared relation: orders`) or that is of your own (`computations of a relation of your own: shipped_orders`) is refused when the declaration is built. An item that is not a computation is refused at once (`only computations can be declared under a relation: orders`).
- A computation of a relation that is not in the same `include` is validated and ignored, like `fields[customer]` without `include=customer`.
- An unknown computation is a 400 that lists every name: `undeclared parameter: include=orders.nope; allowed: orders, orders.details_count, orders.max_price, shipped_orders`.
- The computations of the items are read by the application in a second query ([Execute](/en/execute#the-computations-of-the-items-of-a-relation)): `query.computedRelations()` and `query.computedSelections(relation, root, cq, cb)`.

## Ignore what is not declared

By default, a filter, a sort or a relation that the declaration does not list is a 400. A declaration can skip them instead, one kind at a time:

```java
JpaUrlQuery.of(Order.class)
        .filterable(bind("status"))
        .sortable(bind("order_date"))
        .includable(bind("customer"))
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
