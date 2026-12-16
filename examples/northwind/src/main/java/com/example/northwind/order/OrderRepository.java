package com.example.northwind.order;

import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;
import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;
import static io.github.josiasmk.querybuilder.jpa.Jpa.hibernateFilter;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface OrderRepository extends JpaRepository<Order, Integer>, JpaSpecificationExecutor<Order>, FreightTotals {

    default QueryDeclaration<Order, Query<Order>> declaration() {
        Specification<Order> shipped = (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
        return QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("shipped_date"),
                        bind("freight").operators(GREATER_THAN),
                        bind("country", "customer.address.country"),
                        bind("city", "customer.address.city"),
                        bind("product", "details.product.name"),
                        bind("quantity", "details.quantity"),
                        bind("customer", "customer.id").separator(";"),
                        anyMatch("search", contains("customer.companyName"), contains("employee.lastName")),
                        custom("place", new PlaceFilter()),
                        custom("shipped", (Boolean isShipped) -> isShipped ? shipped : Specification.not(shipped)),
                        hibernateFilter("min_freight", "minFreight"))
                .sortables(
                        bind("freight"),
                        bind("order_date"),
                        bind("company", "customer.companyName"))
                .selectables(
                        bind("id"),
                        bind("order_date"),
                        bind("shipped_date"),
                        bind("freight"),
                        bind("status"))
                .includables(
                        bind("customer"),
                        bind("employee"),
                        bind("details"),
                        bind("details_product", "details.product"),
                        includable.count("details_count", "details"),
                        includable.sum("quantity_total", "details.quantity"))
                .selectables("customer",
                        bind("id"),
                        bind("company_name", "companyName"))
                .defaultSort("-order_date")
                .build();
    }
}
