package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.computed.ComputedQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaComputedQuery<T> extends ComputedQuery {

    Expression<?> compute(Root<T> root, JpaComputedContext context);
}
