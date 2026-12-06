package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.UrlQuery.anyMatch;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.custom;
import static io.github.mkjosias.querybuilder.jpa.Jpa.includable;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default UrlQueryDeclaration<Customer> urlQuery() {
        return UrlQuery.of(Jpa.model(Customer.class))
                .filterables(
                        bind("country", "address.country"),
                        anyMatch("search", contains("companyName"), contains("contactName")))
                .sortables(
                        bind("company_name"),
                        custom("name_length", (root, cb, ascending) -> ascending
                                ? cb.asc(cb.length(root.get("companyName")))
                                : cb.desc(cb.length(root.get("companyName")))))
                .selectables(
                        bind("id"),
                        bind("company_name", "companyName"))
                .includables(
                        bind("orders"),
                        bind("shipped_orders"))
                .includables("orders",
                        includable.count("details_count", "details"),
                        includable.max("max_price", "details.unitPrice"))
                .defaultSort("company_name")
                .build();
    }
}
