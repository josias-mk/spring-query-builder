# Sorts with JPA

This page completes [Sorts](/en/sorts) with what is specific to Spring Data JPA: the code, the primary key when you write your query, and your own sort.

## The code of this page

The whole page uses this repository, except the last part. The controller and `OrderResponse` are those of [Getting started](/en/start-jpa).

```java
package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default UrlQueryDeclaration<Order> urlQuery() {
        return UrlQuery.of(Jpa.model(Order.class))
                // allows sort=id, sort=order_date, sort=freight, and sort=company (the company name of the customer)
                .sortables(
                        bind("id"),
                        bind("order_date"),
                        bind("freight"),
                        bind("company", "customer.companyName"))
                // the sort when the URL has none: the newest first
                .defaultSort("-order_date")
                .build();
    }
}
```

## The sort and the primary key

If your own JPA query groups the rows (`group by`) and uses `Translator.of(query).orders(…)`, that order contains the primary key too. In that case, write your own order.

## Your own sort: `custom`

When the order does not come from a single field, you write it yourself with `custom(name, …)`. This example sorts the customers by the length of their company name. The customer controller follows the same model as the order controller.

```java
package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.custom;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default UrlQueryDeclaration<Customer> urlQuery() {
        return UrlQuery.of(Jpa.model(Customer.class))
                .sortables(
                        bind("company_name"),
                        // your own sort: sort=name_length, or sort=-name_length when ascending is false
                        custom("name_length", (root, cb, ascending) -> ascending
                                ? cb.asc(cb.length(root.get("companyName")))
                                : cb.desc(cb.length(root.get("companyName")))))
                .build();
    }
}
```

The function receives three things from JPA and the library: `root`, the row of the JPA query; `cb`, the JPA `CriteriaBuilder`, which builds expressions; and `ascending`, which is `true` for `sort=name_length` and `false` for `sort=-name_length`. It returns the JPA order to apply.

`GET /customers?sort=name_length` returns `BONAP` ("Bon app'", 8 characters), `ERNSH`, `HANAR`, `FRUIT`, then `ALFKI` ("Alfreds Futterkiste", 19 characters). `sort=-name_length` returns the reverse order.

Your own sort takes its place in the URL like the others: `sort=name_length,company_name` sorts first by length, then by name.

When the client asks for your own sort, `Translator.of(query).filters()` applies the whole order, and `Translator.of(query).sort()` is empty. The service of [Getting started](/en/start-jpa) has nothing to change: it gives `Translator.of(query).sort()` to the page, and `Translator.of(query).filters()` to `findAll`.
