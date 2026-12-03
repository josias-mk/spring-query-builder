package com.example.northwind.customer;

import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.anyMatch;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.custom;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.includable;

import com.example.northwind.order.Order;
import com.example.northwind.order.OrderStatus;
import io.github.mkjosias.querybuilder.jpa.JpaIncludeQuery;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface CustomerRepository extends JpaRepository<Customer, String>, JpaSpecificationExecutor<Customer> {

    @SuppressWarnings("unchecked")
    default JpaUrlQuery<Customer> urlQuery() {
        JpaIncludeQuery<Customer> shippedOrders = (root, cb) -> {
            Join<Customer, Order> join = (Join<Customer, Order>) root.<Customer, Order>fetch("orders", JoinType.LEFT);
            join.on(cb.equal(join.get("status"), OrderStatus.SHIPPED));
        };
        return JpaUrlQuery.of(Customer.class)
                .filterable(
                        bind("country", "address.country"),
                        anyMatch("search", contains("companyName"), contains("contactName")))
                .sortable(
                        bind("company_name"),
                        custom("name_length", (root, cb, ascending) -> ascending
                                ? cb.asc(cb.length(root.get("companyName")))
                                : cb.desc(cb.length(root.get("companyName")))))
                .selectable(
                        bind("id"),
                        bind("company_name", "companyName"))
                .includable(
                    bind("orders"),
                    custom("shipped_orders", shippedOrders)
                )
                .includable("orders",
                        includable.count("details_count", "details"),
                        includable.max("max_price", "details.unitPrice"))
                .defaultSort("company_name")
                .build();
    }
}
