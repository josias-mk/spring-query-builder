package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.declaration.CustomFilter;
import io.github.mkjosias.querybuilder.declaration.ValueFilter;
import io.github.mkjosias.querybuilder.filter.FilterQuery;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

public final class JooqCustomFilter<T, V> implements CustomFilter<T, JooqPathModel<?>> {

    private final String name;
    private final JooqFilterQuery<V> query;
    private final Function<String, V> converter;
    private final List<ValueFilter.Check<V>> checks;

    JooqCustomFilter(String name, JooqFilterQuery<V> query, Function<String, V> converter, List<ValueFilter.Check<V>> checks) {
        this.name = Objects.requireNonNull(name, "name");
        this.query = Objects.requireNonNull(query, "query");
        this.converter = converter;
        this.checks = List.copyOf(checks);
    }

    public JooqCustomFilter<T, V> convert(Function<String, V> converter) {
        return new JooqCustomFilter<>(name, query, Objects.requireNonNull(converter, "converter"), checks);
    }

    public JooqCustomFilter<T, V> validate(Predicate<V> rule, String message) {
        List<ValueFilter.Check<V>> more = new ArrayList<>(checks);
        more.add(new ValueFilter.Check<>(rule, message));
        return new JooqCustomFilter<>(name, query, converter, more);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public FilterQuery<T> query() {
        ValueFilter.Query<T, V> contract = new ValueFilter.Query<>(
                query, JooqFilterQuery.class, value -> new JooqNative<>(query.condition(value)), query::convert, query::validate);
        return new ValueFilter<>(name, contract, converter, checks).filterQuery();
    }
}
