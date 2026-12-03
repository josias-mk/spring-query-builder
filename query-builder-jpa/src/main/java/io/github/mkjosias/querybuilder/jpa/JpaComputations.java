package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.declaration.CustomComputed;
import io.github.mkjosias.querybuilder.declaration.Includable;

public final class JpaComputations {

    JpaComputations() {}

    public <E> JpaAggregate<E> count(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(JpaAggregateQuery.Function.COUNT, path, null));
    }

    public <E> JpaAggregate<E> sum(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(JpaAggregateQuery.Function.SUM, path, null));
    }

    public <E> JpaAggregate<E> min(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(JpaAggregateQuery.Function.MIN, path, null));
    }

    public <E> JpaAggregate<E> max(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(JpaAggregateQuery.Function.MAX, path, null));
    }

    public <E> JpaAggregate<E> avg(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(JpaAggregateQuery.Function.AVG, path, null));
    }

    public <E> JpaAggregate<E> exists(String name, String path) {
        return new JpaAggregate<>(name, new JpaAggregateQuery<>(JpaAggregateQuery.Function.EXISTS, path, null));
    }

    public <E> Includable<E> custom(String name, JpaComputedQuery<E> query) {
        return CustomComputed.of(name, query);
    }
}
