package io.github.josiasmk.querybuilder.filter;

import io.github.josiasmk.querybuilder.condition.Operator;
import java.util.Set;

public sealed interface FilterOption {

    static FilterOption operators(Operator... operators) {
        return new Operators(Set.of(operators));
    }

    static FilterOption separator(String separator) {
        if (separator.isEmpty()) {
            throw new IllegalArgumentException("a separator cannot be empty: use noSeparator()");
        }
        return new Separator(separator);
    }

    static FilterOption noSeparator() {
        return new Separator("");
    }

    record Operators(Set<Operator> operators) implements FilterOption {}

    record Separator(String value) implements FilterOption {}
}
