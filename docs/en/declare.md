# What the URL may ask: `urlQuery()`

For each entity your API exposes, you write once the declaration of what the client of the API may ask for in the URL: which filters, which sorts, which relations, which columns. This declaration is a `UrlQueryDeclaration`. Everything it does not hold is rejected.

## The parts of a declaration

`UrlQuery.of(model)` starts the declaration. `model` says what the declaration is read from: `Jpa.model(Order.class)` for a JPA entity, `Jooq.model(orders)` for a jOOQ table. The complete code is in [What the URL may ask with JPA](/en/declare-jpa) and [with jOOQ](/en/declare-jooq). Each method adds one kind of request:

- `filterables(…)`: the filters, `filter[name]=value`. See [Filters](/en/filters).
- `sortables(…)`: the sorts, `sort=name`. See [Sorts](/en/sorts).
- `includables(…)`: the relations to load and the computations, `include=name`. See [Relations](/en/relations) and [Computations](/en/computations).
- `selectables(…)`: the columns to read, `fields=name`. See [Columns](/en/columns).

In the arguments of these methods, `bind("name")` or `bind("name", "path")` links the name the client writes to the field (of the entity or of the table). `custom("name", …)` adds your own code. `build()` ends the declaration. The result no longer changes and serves every call.

In a name, a dot always means "through a relation". A name with a dot is therefore the path itself: `bind("customer.address.city")` gives `filter[customer.address.city]=Lyon`. A name that differs from its path cannot contain a dot, and neither can a name of your own (`custom("name", …)`, a computation). `bind("customer.name", "customer.companyName")` stops the application from starting with the message `a name with a dot must be the path itself: customer.name`; write `bind("customer_name", "customer.companyName")`.

## Several declarations for one entity: `@Declaration`

Two routes may expose the same orders with different rights. In Northwind, a partner may only sort the orders by date. The staff may filter by status and sort by freight.

Each extra declaration has a name, given by `@Declaration("name")` on a method that returns a `UrlQueryDeclaration`. The parameter of the controller picks the declaration by this name, with the same annotation. The method may be in any bean of the application: the repository, the controller, or a `@Component` class of yours. It takes no argument. A name is unique for one entity or one table, in the whole application. The code is in [with JPA](/en/declare-jpa#a-named-declaration) and [with jOOQ](/en/declare-jooq#a-named-declaration).

## What is checked at startup

When the application starts, the library calls every `urlQuery()` and `@Declaration` method, and checks each declaration. A mistake stops the application from starting, with a message that names the faulty method:

- two declarations with the same name for the same entity:
  ```
  IllegalStateException: two declarations named 'partner' for com.example.northwind.order.Order: com.example.northwind.order.StaffOrderController.staffQuery() and com.example.northwind.order.OrderRepository.partnerQuery()
  ```
- a badly built declaration, for example two filters with the same name:
  ```
  IllegalStateException: com.example.northwind.order.StaffOrderController.staffQuery(): filter declared twice: status
  ```
- a `@Declaration` method that takes an argument or does not return a `UrlQueryDeclaration`;
- two repositories of the same entity that each have a `urlQuery()`, and neither is `@Primary`;
- a path that does not exist in the entity: `"customer.adress.city"` gives `No property 'adress' found for type 'Customer'; Did you mean 'address'`.

Each `ParsedQuery` parameter of a controller must find its declaration. A name asked for by `@Declaration("name")` but written nowhere stops the application from starting, with a message that names the controller method and says where to add the declaration.

## Without Spring MVC

The controller receives `query` thanks to the web module. Elsewhere, for example in a scheduled job or in a Spring functional route (`RouterFunction`, where you write `declaration.read(request.params())`, with `declaration` your declaration and `request` the `ServerRequest`), you read the parameters yourself with `read(…)`, which takes a map: each name with its list of values, as in the URL. `read` checks and rejects exactly as for an HTTP call. The code is in [What the URL may ask with JPA](/en/declare-jpa#without-spring-mvc).
