package com.example.northwind.order;

import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.jpa.JpaFilterRule;
import org.springframework.data.jpa.domain.Specification;

final class PlaceRule implements JpaFilterRule<Order> {

    @Override
    public Specification<Order> specification(String raw) {
        String[] parts = raw.split(":", 2);
        if (parts.length != 2) {
            throw new InvalidFilterValueException("place", "expected country:city, for example France:Lyon");
        }
        return (order, query, cb) -> cb.and(
                cb.equal(order.get("customer").get("address").get("country"), parts[0]),
                cb.equal(order.get("customer").get("address").get("city"), parts[1]));
    }
}
