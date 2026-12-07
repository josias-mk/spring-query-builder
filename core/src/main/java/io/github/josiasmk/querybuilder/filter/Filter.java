package io.github.josiasmk.querybuilder.filter;

import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.conversion.Conversion;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import java.util.List;

public interface Filter<T> {

    String name();

    Condition<T> read(String operator, List<String> values, Conversion conversion);

    default Condition<T> read(String quantifier, String operator, List<String> values, Conversion conversion) {
        if (!quantifier.isEmpty()) {
            throw new UnknownParameterException("filter[" + name() + "][" + quantifier + "]", List.of());
        }
        return read(operator, values, conversion);
    }

    default List<String> paths() {
        return List.of();
    }

    default List<Class<?>> valueTypes() {
        return List.of();
    }

    default FilterDescription describe() {
        return new FilterDescription(name(), List.of(), false);
    }
}
