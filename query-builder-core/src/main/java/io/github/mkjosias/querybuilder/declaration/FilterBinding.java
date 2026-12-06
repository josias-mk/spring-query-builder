package io.github.mkjosias.querybuilder.declaration;

import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.filter.FilterOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record FilterBinding(Binding property, List<FilterOption> options, Operator compare)
        implements Filterable<Object, Object> {

    public FilterBinding {
        Objects.requireNonNull(property, "property");
        options = List.copyOf(options);
        if (compare != null && !options.isEmpty()) {
            throw new IllegalStateException("compare cannot be combined with only or separator: " + property.name());
        }
    }

    public FilterBinding operators(Operator... operators) {
        return with(FilterOption.operators(operators));
    }

    public FilterBinding separator(String separator) {
        return with(FilterOption.separator(separator));
    }

    public FilterBinding noSeparator() {
        return with(FilterOption.noSeparator());
    }

    public FilterBinding compare(Operator operator) {
        return new FilterBinding(property, options, Objects.requireNonNull(operator, "operator"));
    }

    private FilterBinding with(FilterOption option) {
        List<FilterOption> more = new ArrayList<>(options);
        more.add(option);
        return new FilterBinding(property, more, compare);
    }
}
