# Declaration

For each entity your API exposes, you write once the declaration of what the client of the API may ask for in the URL: which filters, which sorts, which relations, which columns. This declaration is a `QueryDeclaration`. Its second type is the one of the read query that `read(…)` returns: the `Query` of the JPA module (`io.github.josiasmk.querybuilder.jpa`) for a declaration written with `Jpa.model`, the one of the jOOQ module (`io.github.josiasmk.querybuilder.jooq`) for `Jooq.model`. Both extend `BaseQuery` (`io.github.josiasmk.querybuilder`), which holds what does not depend on the tool, such as `includes(…)`. Everything it does not hold is rejected.

## The parts of a declaration

`QueryDeclaration.of(model)` starts the declaration. `model` says what the declaration is read from: `Jpa.model(Order.class)` for a JPA entity, `Jooq.model(orders)` for a jOOQ table. The complete code is in [Declaration with JPA](/en/declare-jpa) and [with jOOQ](/en/declare-jooq). Each method adds one kind of request:

- `filterables(…)`: the filters, `filter[name]=value`. See [Filters](/en/filters).
- `sortables(…)`: the sorts, `sort=name`. See [Sorts](/en/sorts).
- `includables(…)`: the relations to load and the computations, `include=name`. See [Relations](/en/relations) and [Computations](/en/computations).
- `selectables(…)`: the columns to read, `fields=name`. See [Columns](/en/columns).

In the arguments of these methods, `bind("name")` or `bind("name", "path")` links the name the client writes to the field (of the entity or of the table). `custom("name", …)` adds your own code. `build()` ends the declaration. The result no longer changes and serves every call.

In a name, a dot always means "through a relation". A name with a dot is therefore the path itself: `bind("customer.address.city")` gives `filter[customer.address.city]=Lyon`. A name that differs from its path cannot contain a dot, and neither can a name of your own (`custom("name", …)`, a computation). `bind("customer.name", "customer.companyName")` stops the application from starting with the message `a name with a dot must be the path itself: customer.name`; write `bind("customer_name", "customer.companyName")`.

## Several declarations for one entity: `@Declaration`

Two routes may expose the same orders with different rights. In Northwind, a partner may only sort the orders by date. The staff may filter by status and sort by freight.

Each extra declaration has a name, given by `@Declaration("name")` on a method that returns a `QueryDeclaration`. The parameter of the controller picks the declaration by this name, with the same annotation. The method may be in any bean of the application: the repository, the controller, or a `@Component` class of yours. It takes no argument. A name is unique for one entity or one table, in the whole application. The code is in [with JPA](/en/declare-jpa#a-named-declaration) and [with jOOQ](/en/declare-jooq#a-named-declaration).

## What is checked at startup

When the application starts, every `declaration()` and `@Declaration` method is called, and its declaration is checked. A mistake stops the application from starting, with a message that names the faulty method:

- two declarations with the same name for the same entity:
  ```
  IllegalStateException: two declarations named 'partner' for com.example.northwind.order.Order: com.example.northwind.order.StaffOrderController.staffQuery() and com.example.northwind.order.OrderRepository.partnerQuery()
  ```
- a badly built declaration, for example two filters with the same name:
  ```
  IllegalStateException: com.example.northwind.order.StaffOrderController.staffQuery(): filter declared twice: status
  ```
- a `@Declaration` method that takes an argument or does not return a `QueryDeclaration`;
- two repositories of the same entity that each have a `declaration()`, and neither is `@Primary`;
- a controller parameter of another tool than its declaration, for example the `Query` of the jOOQ module for a declaration written with `Jpa.model`, with the message `the declaration is written for io.github.josiasmk.querybuilder.jpa.Query but the parameter is a io.github.josiasmk.querybuilder.jooq.Query`;
- a path that does not exist in the entity: `"customer.adress.city"` gives `No property 'adress' found for type 'Customer'; Did you mean 'address'`.

Each read-query parameter of a controller (the `Query` of your tool) must find its declaration. A name asked for by `@Declaration("name")` but written nowhere stops the application from starting, with a message that names the controller method and says where to add the declaration.
