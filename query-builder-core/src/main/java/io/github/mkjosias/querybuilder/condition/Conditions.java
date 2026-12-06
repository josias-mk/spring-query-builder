package io.github.mkjosias.querybuilder.condition;

import java.util.Collection;
import java.util.List;
import org.springframework.data.core.TypedPropertyPath;

public final class Conditions {

    private Conditions() {}

    public static <T, V> FieldCondition<T, V> field(TypedPropertyPath<T, V> property) {
        return new FieldCondition<>(property.toDotPath());
    }

    public static final class FieldCondition<T, V> {

        private final String path;

        private FieldCondition(String path) {
            this.path = path;
        }

        public Condition<T> is(V value) {
            return new Comparison<T>(path, Operator.IS, List.of(value));
        }

        public Condition<T> isNot(V value) {
            return new Comparison<T>(path, Operator.IS_NOT, List.of(value));
        }

        public Condition<T> exact(V value) {
            return new Comparison<T>(path, Operator.EXACT, List.of(value));
        }

        public Condition<T> greaterThan(V value) {
            return new Comparison<T>(path, Operator.GREATER_THAN, List.of(value));
        }

        public Condition<T> lessThan(V value) {
            return new Comparison<T>(path, Operator.LESS_THAN, List.of(value));
        }

        public Condition<T> startsWith(V value) {
            return new Comparison<T>(path, Operator.STARTS_WITH, List.of(value));
        }

        public Condition<T> endsWith(V value) {
            return new Comparison<T>(path, Operator.ENDS_WITH, List.of(value));
        }

        public Condition<T> contains(V value) {
            return new Comparison<T>(path, Operator.CONTAINS, List.of(value));
        }

        public Condition<T> in(Collection<? extends V> values) {
            return new Comparison<T>(path, Operator.IN, List.copyOf(values));
        }

        public Condition<T> atLeast(V value) {
            return new Comparison<T>(path, Operator.AT_LEAST, List.of(value));
        }

        public Condition<T> atMost(V value) {
            return new Comparison<T>(path, Operator.AT_MOST, List.of(value));
        }

        public Condition<T> between(V from, V to) {
            return new Comparison<T>(path, Operator.BETWEEN, List.of(from, to));
        }

        public Condition<T> isEmpty() {
            return new Comparison<T>(path, Operator.IS_EMPTY, List.of());
        }

        public Condition<T> isNotEmpty() {
            return new Comparison<T>(path, Operator.IS_NOT_EMPTY, List.of());
        }
    }
}
