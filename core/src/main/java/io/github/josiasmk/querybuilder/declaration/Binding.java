package io.github.josiasmk.querybuilder.declaration;

import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.filter.FilterOption;
import io.github.josiasmk.querybuilder.filter.Names;
import java.util.List;
import java.util.Objects;

public record Binding(String name, String path)
        implements Filterable<Object, Object>, Sortable<Object, Object>, Includable<Object, Object>, Selectable<Object> {

    public Binding {
        Objects.requireNonNull(name, "name");
    }

    public String resolved() {
        return path == null ? Names.property(name) : path;
    }

    public FilterBinding operators(Operator... operators) {
        return new FilterBinding(this, List.of(FilterOption.operators(operators)), null);
    }

    public FilterBinding separator(String separator) {
        return new FilterBinding(this, List.of(FilterOption.separator(separator)), null);
    }

    public FilterBinding noSeparator() {
        return new FilterBinding(this, List.of(FilterOption.noSeparator()), null);
    }

    public FilterBinding compare(Operator operator) {
        return new FilterBinding(this, List.of(), Objects.requireNonNull(operator, "operator"));
    }
}
