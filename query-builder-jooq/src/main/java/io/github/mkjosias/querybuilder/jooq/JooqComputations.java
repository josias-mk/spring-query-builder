package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.computed.Aggregation;
import io.github.mkjosias.querybuilder.declaration.CustomComputed;
import io.github.mkjosias.querybuilder.declaration.Includable;

public final class JooqComputations {

    JooqComputations() {}

    public <E> JooqAggregate<E> count(String name, String path) {
        return new JooqAggregate<>(name, new JooqAggregateQuery(Aggregation.Function.COUNT, path, null));
    }

    public <E> JooqAggregate<E> sum(String name, String path) {
        return new JooqAggregate<>(name, new JooqAggregateQuery(Aggregation.Function.SUM, path, null));
    }

    public <E> JooqAggregate<E> min(String name, String path) {
        return new JooqAggregate<>(name, new JooqAggregateQuery(Aggregation.Function.MIN, path, null));
    }

    public <E> JooqAggregate<E> max(String name, String path) {
        return new JooqAggregate<>(name, new JooqAggregateQuery(Aggregation.Function.MAX, path, null));
    }

    public <E> JooqAggregate<E> avg(String name, String path) {
        return new JooqAggregate<>(name, new JooqAggregateQuery(Aggregation.Function.AVG, path, null));
    }

    public <E> JooqAggregate<E> exists(String name, String path) {
        return new JooqAggregate<>(name, new JooqAggregateQuery(Aggregation.Function.EXISTS, path, null));
    }

    public <E> Includable<E, JooqPathModel<?>> custom(String name, JooqComputedQuery query) {
        return CustomComputed.of(name, query);
    }
}
