package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.filter.FilterRules.anyMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.rule;

import com.example.northwind.order.Order;
import com.example.northwind.order.OrderStatus;
import io.github.mkjosias.querybuilder.jpa.JpaIncludeRule;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.jpa.JpaValueRules;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    @SuppressWarnings("unchecked")
    default JpaUrlQuery<Customer> urlQuery() {
        JpaIncludeRule<Customer> shippedOrders = (root, cb) -> {
            Join<Customer, Order> join = (Join<Customer, Order>) root.<Customer, Order>fetch("orders", JoinType.LEFT);
            join.on(cb.equal(join.get("status"), OrderStatus.SHIPPED));
        };
        return JpaUrlQuery.of(Customer.class)
                .filterable(
                        property("country", "address.country"),
                        rule("search", anyMatch(contains("companyName"), contains("contactName"))))
                .sortable(
                        property("company_name"),
                        rule("name_length", (root, cb, ascending) -> ascending
                                ? cb.asc(cb.length(root.get("companyName")))
                                : cb.desc(cb.length(root.get("companyName")))))
                .selectable(
                        property("id"),
                        property("company_name", "companyName"))
                .includable(
                    property("orders"),
                    rule("shipped_orders", shippedOrders)
                )
                .includable("orders",
                        rule("details_count", JpaValueRules.count("details")),
                        rule("max_price", JpaValueRules.max("details.unitPrice")))
                .defaultSort("company_name")
                .build();
    }
}
