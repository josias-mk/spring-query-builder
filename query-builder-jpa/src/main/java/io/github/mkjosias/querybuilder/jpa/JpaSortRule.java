package io.github.mkjosias.querybuilder.jpa;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaSortRule<T> {

    Order order(Root<T> root, CriteriaBuilder builder, boolean ascending);
}
