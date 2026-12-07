package io.github.josiasmk.querybuilder.filter;

import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.conversion.Conversion;
import io.github.josiasmk.querybuilder.path.PathModel;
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
