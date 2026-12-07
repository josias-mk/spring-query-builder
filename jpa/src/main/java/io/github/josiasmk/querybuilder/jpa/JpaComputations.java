package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.computed.Aggregation;
import io.github.josiasmk.querybuilder.declaration.CustomComputed;
import io.github.josiasmk.querybuilder.declaration.Includable;

public final class JpaComputations {

    JpaComputations() {}

    public <E> JpaAggregate<E> count(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(Aggregation.Function.COUNT, path, null));
    }

    public <E> JpaAggregate<E> sum(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(Aggregation.Function.SUM, path, null));
    }

    public <E> JpaAggregate<E> min(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(Aggregation.Function.MIN, path, null));
    }

    public <E> JpaAggregate<E> max(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(Aggregation.Function.MAX, path, null));
    }

    public <E> JpaAggregate<E> avg(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(Aggregation.Function.AVG, path, null));
    }

    public <E> JpaAggregate<E> exists(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(Aggregation.Function.EXISTS, path, null));
    }

    public <E> Includable<E, JpaPathModel<?>> custom(String name, JpaComputedQuery<E> query) {
        return CustomComputed.of(name, query);
    }
}
