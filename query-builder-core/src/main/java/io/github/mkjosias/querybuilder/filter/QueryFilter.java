package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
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
    public Condition<T> read(String operator, List<String> values, Conversion conversion) {
        if (!operator.isEmpty()) {
            throw new UnknownParameterException("filter[" + name + "][" + operator + "]", List.of());
        }
        try {
            return query.read(values.get(values.size() - 1), conversion);
        } catch (IllegalArgumentException e) {
            throw new InvalidFilterValueException(name, e.getMessage());
        }
    }
}
