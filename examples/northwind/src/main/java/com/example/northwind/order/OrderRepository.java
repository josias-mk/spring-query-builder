package com.example.northwind.order;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.filter.FilterRules.anyMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.rule;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.spec;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.jpa.JpaValueRules;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order> {

    default JpaUrlQuery<Order> urlQuery() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return JpaUrlQuery.of(Order.class)
                .filterable(
                        property("status"),
                        property("order_date"),
                        property("shipped_date"),
                        property("freight").operators(GREATER_THAN),
                        property("country", "customer.address.country"),
                        property("city", "customer.address.city"),
                        property("customer", "customer.id").separator(";"),
                        rule("search", anyMatch(contains("customer.companyName"), contains("employee.lastName"))),
                        rule("place", new PlaceRule()),
                        rule("shipped", spec(shipped)))
                .sortable(
                        property("freight"),
                        property("order_date"),
                        property("company", "customer.companyName"))
                .selectable(
                        property("id"),
                        property("order_date"),
                        property("shipped_date"),
                        property("freight"),
                        property("status"))
                .includable(
                        property("customer"),
                        property("details"),
                        property("details_product", "details.product"),
                        rule("details_count", JpaValueRules.count("details")),
                        rule("quantity_total", JpaValueRules.sum("details.quantity")))
                .selectable("customer",
                        property("id"),
                        property("company_name", "companyName"))
                .defaultSort("-order_date")
                .build();
    }
}
