package io.github.mkjosias.querybuilder.jpa;

public final class JpaValueRules {

    private JpaValueRules() {}

    public static <T> JpaAggregateRule<T> count(String path) {
        return new JpaAggregateRule<>(JpaAggregateRule.Function.COUNT, path, null);
    }

    public static <T> JpaAggregateRule<T> sum(String path) {
        return new JpaAggregateRule<>(JpaAggregateRule.Function.SUM, path, null);
    }

    public static <T> JpaAggregateRule<T> min(String path) {
        return new JpaAggregateRule<>(JpaAggregateRule.Function.MIN, path, null);
    }

    public static <T> JpaAggregateRule<T> max(String path) {
        return new JpaAggregateRule<>(JpaAggregateRule.Function.MAX, path, null);
    }

    public static <T> JpaAggregateRule<T> avg(String path) {
        return new JpaAggregateRule<>(JpaAggregateRule.Function.AVG, path, null);
    }

    public static <T> JpaAggregateRule<T> exists(String path) {
        return new JpaAggregateRule<>(JpaAggregateRule.Function.EXISTS, path, null);
    }
}
