package io.github.mkjosias.querybuilder.jooq;

import org.jooq.Condition;

@FunctionalInterface
public interface JooqFilterQuery<V> {

    Condition condition(V value);

    default V convert(String raw) {
        throw new UnsupportedOperationException("no conversion of its own");
    }

    default void validate(V value) {}
}
