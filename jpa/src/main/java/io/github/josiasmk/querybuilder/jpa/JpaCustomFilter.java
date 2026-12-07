package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.declaration.CustomFilter;
import io.github.josiasmk.querybuilder.declaration.ValueFilter;
import io.github.josiasmk.querybuilder.filter.FilterQuery;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class JpaCustomFilter<T, V> implements CustomFilter<T, JpaPathModel<?>> {

    private final String name;
    private final JpaFilterQuery<T, V> query;
    private final Function<String, V> converter;
    private final List<ValueFilter.Check<V>> checks;

    JpaCustomFilter(String name, JpaFilterQuery<T, V> query, Function<String, V> converter, List<ValueFilter.Check<V>> checks) {
        this.name = Objects.requireNonNull(name, "name");
        this.query = Objects.requireNonNull(query, "query");
        this.converter = converter;
        this.checks = List.copyOf(checks);
    }

    public JpaCustomFilter<T, V> convert(Function<String, V> converter) {
        return new JpaCustomFilter<>(name, query, Objects.requireNonNull(converter, "converter"), checks);
    }

    public JpaCustomFilter<T, V> validate(Predicate<V> rule, String message) {
        List<ValueFilter.Check<V>> more = new ArrayList<>(checks);
        more.add(new ValueFilter.Check<>(rule, message));
        return new JpaCustomFilter<>(name, query, converter, more);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public FilterQuery<T> query() {
        ValueFilter.Query<T, V> contract = new ValueFilter.Query<>(
                query, JpaFilterQuery.class, value -> new JpaNative<>(query.condition(value)), query::convert, query::validate);
        return new ValueFilter<>(name, contract, converter, checks).filterQuery();
    }
}
