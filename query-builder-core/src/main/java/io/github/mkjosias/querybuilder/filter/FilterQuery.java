package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.path.PathModel;
import java.util.List;

@FunctionalInterface
public interface FilterQuery<T> {

    Condition<T> read(String raw, Conversion conversion);

    default void bind(PathModel paths) {}

    default List<String> paths() {
        return List.of();
    }

    default List<Class<?>> valueTypes() {
        return List.of();
    }
}
