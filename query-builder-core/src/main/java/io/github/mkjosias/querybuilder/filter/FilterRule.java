package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;

@FunctionalInterface
public interface FilterRule<T> {

    Condition<T> read(String raw, Conversion conversion);

    default void bind(Class<T> type) {}
}
