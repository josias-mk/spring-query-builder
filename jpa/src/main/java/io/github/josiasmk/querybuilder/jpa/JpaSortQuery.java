package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.sort.SortQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaSortQuery<T> extends SortQuery {

    Order order(Root<T> root, CriteriaBuilder builder, boolean ascending);
}
