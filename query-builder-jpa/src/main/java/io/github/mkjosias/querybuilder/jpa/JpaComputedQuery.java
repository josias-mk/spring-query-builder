package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.computed.ComputedQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaComputedQuery<T> extends ComputedQuery {

    Expression<?> compute(Root<T> root, JpaComputedContext context);
}
