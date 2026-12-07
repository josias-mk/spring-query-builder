package io.github.josiasmk.querybuilder.filter;

import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.conversion.Conversion;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import java.util.List;

public final class QueryFilter<T> implements Filter<T> {

    private final String name;
    private final FilterQuery<T> query;

    public QueryFilter(String name, FilterQuery<T> query) {
        this.name = name;
        this.query = query;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<String> paths() {
        return query.paths();
    }

    @Override
    public List<Class<?>> valueTypes() {
        return query.valueTypes();
    }

    @Override
    public Condition<T> read(String operator, List<String> values, Conversion conversion) {
        if (!operator.isEmpty()) {
            throw new UnknownParameterException("filter[" + name + "][" + operator + "]", List.of());
        }
        if (values.size() != 1) {
            throw new InvalidFilterValueException(name, "expected one value");
        }
        try {
            return query.read(values.get(0), conversion);
        } catch (IllegalArgumentException e) {
            throw new InvalidFilterValueException(name, e.getMessage());
        }
    }
}
