package com.example.northwind.customer;

import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;
import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    default QueryDeclaration<Customer, Query<Customer>> declaration() {
        return QueryDeclaration.of(Jpa.model(Customer.class))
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
