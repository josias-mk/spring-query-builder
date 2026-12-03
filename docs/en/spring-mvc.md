# Spring MVC

The module `query-builder-web` gives the controller the reading of the URL as an argument: no `@RequestParam` map, no call to `read(params)`.

```
GET /staff/orders?filter[status]=SHIPPED&sort=-freight
  │
  ▼ argument @UrlQuery("staff") JpaParsedQuery<Order> query
  │   finds the declaration "staff": a method of the controller, the repository of the entity, or a bean
  │   reads the parameters of the current request, checks them
  ▼
query.where() · query.sort()
```

## Register the argument

One annotation on a configuration class or on the application class:

```java
@EnableUrlQuerySupport
```

`@Import(UrlQueryWebConfiguration.class)` does the same: the annotation only imports that class.

Without Spring MVC, the core and the JPA module still work: `urlQuery.read(params)` reads a `Map` of parameters.

## Where the declaration lives

Three places, all equal; none is mandatory. The library looks in this order and keeps the first it finds:

1. **A method of the controller**, annotated `@UrlQueryDeclaration`, that receives the builder of the entity (below).
2. **The repository of the entity**: a method `urlQuery()` without argument that returns a `JpaUrlQuery<Order>`.
3. **A bean** `JpaUrlQuery<Order>` (below).

The declaration is built once; it is kept and shared by all requests. A parameter `JpaParsedQuery<Order>` without annotation uses the method without a name, `urlQuery()`, or the only bean of that entity. The Northwind example declares on the repositories ([A complete example](/en/example)); see [Declare what the URL may ask](/en/declare) for what a declaration says.

### On the repository

```java
package com.example.northwind.product;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    default JpaUrlQuery<Product> urlQuery() {
        return JpaUrlQuery.of(Product.class)
                .filterable(
                        bind("category", "category.name"),
                        bind("discontinued"),
                        bind("tag", "tags"),
                        bind("rating_over", "rating").compare(GREATER_THAN))
                .sortable(
                        bind("name"),
                        bind("unit_price"))
                .includable(bind("category"))
                .defaultSort("name")
                .build();
    }
}
```

`@UrlQuery("staff")` on a parameter looks for the method `staff()` of the repository instead of `urlQuery()`.

## In the controller

A method annotated `@UrlQueryDeclaration` receives a builder of the entity and declares what the URL may ask. It is called once. A parameter `JpaParsedQuery<Order>` without annotation uses the method without a name.

## Several declarations for one entity

An entity can have a different declaration at each entry point. A name links the method to the parameter:

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.web.UrlQuery;
import io.github.mkjosias.querybuilder.web.UrlQueryDeclaration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderReportController {

    @UrlQueryDeclaration("staff")
    void staff(JpaUrlQuery.Builder<Order> urlQuery) {
        urlQuery.filterable(bind("status")).sortable(bind("freight"));
    }

    @UrlQueryDeclaration("partner")
    void partner(JpaUrlQuery.Builder<Order> urlQuery) {
        urlQuery.sortable(bind("order_date"));
    }

    @GetMapping("/staff/orders")
    String staffOrders(@UrlQuery("staff") JpaParsedQuery<Order> query) {
        return query.sort().toString();
    }

    @GetMapping("/partner/orders")
    String partnerOrders(@UrlQuery("partner") JpaParsedQuery<Order> query) {
        return query.sort().toString();
    }
}
```

`/staff/orders?filter[status]=SHIPPED&sort=freight` is read. `/partner/orders?filter[status]=SHIPPED` is a 400 on `filter[status]`: that declaration does not allow it.

## A declaration in a bean

When no method of the controller has the name, a bean of that name is used: `@UrlQuery("archive")` finds the bean `archive`. A parameter without annotation uses the only `JpaUrlQuery<Order>` bean.

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OrderDeclarations {

    @Bean
    JpaUrlQuery<Order> archive() {
        return JpaUrlQuery.of(Order.class).filterable(bind("status")).build();
    }
}
```

## When nothing is found

If no method of the controller, no method of the repository and no bean has the name, the first request fails with an `IllegalStateException` that names the declaration and the entity. A URL that the declaration refuses throws the `UrlQueryException` of the library: turn it into a 400 or 422 answer as shown in [Validate what the client sends](/en/validate).
