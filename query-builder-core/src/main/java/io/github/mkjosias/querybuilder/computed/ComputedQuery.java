package io.github.mkjosias.querybuilder.computed;

import java.util.List;

public interface ComputedQuery {

    default void bind(Class<?> type) {}

    default List<String> paths() {
        return List.of();
    }
}
