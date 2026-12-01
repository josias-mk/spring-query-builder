package io.github.mkjosias.querybuilder.value;

import java.util.List;

public interface ValueRule {

    default void bind(Class<?> type) {}

    default List<String> paths() {
        return List.of();
    }
}
