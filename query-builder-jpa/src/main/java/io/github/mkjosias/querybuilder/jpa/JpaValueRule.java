package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.value.ValueRule;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaValueRule<T> extends ValueRule {

    Expression<?> value(Root<T> root, JpaValueContext context);
}
