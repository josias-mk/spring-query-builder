package io.github.josiasmk.querybuilder.jpa;

import org.springframework.data.jpa.domain.Specification;

@FunctionalInterface
public interface JpaFilterQuery<T, V> {

    Specification<T> condition(V value);

    default V convert(String raw) {
        throw new UnsupportedOperationException("no conversion of its own");
    }

    default void validate(V value) {}
}
