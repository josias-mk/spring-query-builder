package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import java.util.List;

public interface Filter<T> {

    String name();

    Condition<T> read(String operator, List<String> values, Conversion conversion);

    default List<String> paths() {
        return List.of();
    }
}
