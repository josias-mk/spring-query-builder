package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Operator;
import java.util.Set;

public sealed interface FilterOption {

    static FilterOption only(Operator... operators) {
        return new Only(Set.of(operators));
    }

    static FilterOption separator(String separator) {
        return new Separator(separator);
    }

    record Only(Set<Operator> operators) implements FilterOption {}

    record Separator(String value) implements FilterOption {}
}
