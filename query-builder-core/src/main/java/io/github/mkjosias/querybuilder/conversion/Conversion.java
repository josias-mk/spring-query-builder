package io.github.mkjosias.querybuilder.conversion;

public interface Conversion {

    <V> V convert(String raw, Class<V> type);

    default boolean supports(Class<?> type) {
        return true;
    }
}
