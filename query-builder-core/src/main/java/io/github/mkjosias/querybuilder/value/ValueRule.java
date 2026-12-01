package io.github.mkjosias.querybuilder.value;

public interface ValueRule {

    default void bind(Class<?> type) {}
}
