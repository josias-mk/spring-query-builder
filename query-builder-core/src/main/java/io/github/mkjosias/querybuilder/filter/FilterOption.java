package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Operator;
import java.util.Set;

public sealed interface FilterOption {

    static FilterOption operators(Operator... operators) {
        return new Operators(Set.of(operators));
    }

    static FilterOption separator(String separator) {
        return new Separator(separator);
    }

    record Operators(Set<Operator> operators) implements FilterOption {}

    record Separator(String value) implements FilterOption {}
}
