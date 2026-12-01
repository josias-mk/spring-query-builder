package io.github.mkjosias.querybuilder.entry;

import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.filter.FilterOption;
import io.github.mkjosias.querybuilder.filter.Names;
import java.util.List;
import java.util.Objects;

public record Property(String name, String path)
        implements FilterEntry<Object>, SortEntry<Object>, IncludeEntry<Object>, SelectEntry<Object> {

    public Property {
        Objects.requireNonNull(name, "name");
    }

    public String resolved() {
        return path == null ? Names.property(name) : path;
    }

    public FilterProperty operators(Operator... operators) {
        return new FilterProperty(this, List.of(FilterOption.operators(operators)), null);
    }

    public FilterProperty separator(String separator) {
        return new FilterProperty(this, List.of(FilterOption.separator(separator)), null);
    }

    public FilterProperty compare(Operator operator) {
        return new FilterProperty(this, List.of(), Objects.requireNonNull(operator, "operator"));
    }
}
