package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.sort.SortQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaSortQuery<T> extends SortQuery {

    Order order(Root<T> root, CriteriaBuilder builder, boolean ascending);
}
