package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import java.util.List;

@FunctionalInterface
public interface FilterQuery<T> {

    Condition<T> read(String raw, Conversion conversion);

    default void bind(Class<T> type) {}

    default List<String> paths() {
        return List.of();
    }
}
