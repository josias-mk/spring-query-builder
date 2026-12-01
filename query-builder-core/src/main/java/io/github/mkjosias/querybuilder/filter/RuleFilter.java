package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import java.util.List;

public final class RuleFilter<T> implements Filter<T> {

    private final String name;
    private final FilterRule<T> rule;

    public RuleFilter(String name, FilterRule<T> rule) {
        this.name = name;
        this.rule = rule;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<String> paths() {
        return rule.paths();
    }

    @Override
    public Condition<T> read(String operator, List<String> values, Conversion conversion) {
        if (!operator.isEmpty()) {
            throw new UnknownParameterException("filter[" + name + "][" + operator + "]", List.of());
        }
        try {
            return rule.read(values.get(values.size() - 1), conversion);
        } catch (IllegalArgumentException e) {
            throw new InvalidFilterValueException(name, e.getMessage());
        }
    }
}
