package io.github.mkjosias.querybuilder.entry;

import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.filter.FilterOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record FilterProperty(Property property, List<FilterOption> options, Operator compare)
        implements FilterEntry<Object> {

    public FilterProperty {
        Objects.requireNonNull(property, "property");
        options = List.copyOf(options);
        if (compare != null && !options.isEmpty()) {
            throw new IllegalStateException("compare cannot be combined with only or separator: " + property.name());
        }
    }

    public FilterProperty operators(Operator... operators) {
        return with(FilterOption.operators(operators));
    }

    public FilterProperty separator(String separator) {
        return with(FilterOption.separator(separator));
    }

    public FilterProperty compare(Operator operator) {
        return new FilterProperty(property, options, Objects.requireNonNull(operator, "operator"));
    }

    private FilterProperty with(FilterOption option) {
        List<FilterOption> more = new ArrayList<>(options);
        more.add(option);
        return new FilterProperty(property, more, compare);
    }
}
