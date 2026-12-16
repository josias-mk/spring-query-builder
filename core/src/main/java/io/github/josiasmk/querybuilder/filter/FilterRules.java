package io.github.josiasmk.querybuilder.filter;

import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.conversion.Conversion;
import java.util.List;
import java.util.Set;
import io.github.josiasmk.querybuilder.path.PathModel;
import io.github.josiasmk.querybuilder.path.ResolvedPath;
import java.util.function.BinaryOperator;

public final class FilterRules {

    private static final Set<Operator> SINGLE = Set.of(
            Operator.IS, Operator.IS_NOT, Operator.GREATER_THAN, Operator.AT_LEAST, Operator.LESS_THAN,
            Operator.AT_MOST, Operator.CONTAINS, Operator.STARTS_WITH, Operator.ENDS_WITH, Operator.EXACT);

    private FilterRules() {}

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> FilterQuery<T> anyMatch(FilterQuery<T>... members) {
        return new Group<>(List.of(members), Condition::or);
    }

    @SafeVarargs
    @SuppressWarnings("varargs")
    public static <T> FilterQuery<T> allMatch(FilterQuery<T>... members) {
        return new Group<>(List.of(members), Condition::and);
    }

    public static <T> FilterQuery<T> compare(Operator operator, String path) {
        if (!SINGLE.contains(operator)) {
            throw new IllegalArgumentException("no single comparison for " + operator.name());
        }
        return new OperatorRule<>(operator, path);
    }

    public static <T> FilterQuery<T> eq(String path) {
        return compare(Operator.IS, path);
    }

    public static <T> FilterQuery<T> ne(String path) {
        return compare(Operator.IS_NOT, path);
    }

    public static <T> FilterQuery<T> exact(String path) {
        return compare(Operator.EXACT, path);
    }

    public static <T> FilterQuery<T> gt(String path) {
        return compare(Operator.GREATER_THAN, path);
    }

    public static <T> FilterQuery<T> gte(String path) {
        return compare(Operator.AT_LEAST, path);
    }

    public static <T> FilterQuery<T> lt(String path) {
        return compare(Operator.LESS_THAN, path);
    }

    public static <T> FilterQuery<T> lte(String path) {
        return compare(Operator.AT_MOST, path);
    }

    public static <T> FilterQuery<T> contains(String path) {
        return compare(Operator.CONTAINS, path);
    }

    public static <T> FilterQuery<T> starts(String path) {
        return compare(Operator.STARTS_WITH, path);
    }

    public static <T> FilterQuery<T> ends(String path) {
        return compare(Operator.ENDS_WITH, path);
    }

    private record Group<T>(List<FilterQuery<T>> members, BinaryOperator<Condition<T>> combiner) implements FilterQuery<T> {

        Group {
            if (members.isEmpty()) {
                throw new IllegalArgumentException("a group needs at least one member");
            }
        }

        @Override
        public Condition<T> read(String raw, Conversion conversion) {
            return members.stream().map(member -> member.read(raw, conversion)).reduce(combiner).orElseThrow();
        }

        @Override
        public void bind(PathModel paths) {
            members.forEach(member -> member.bind(paths));
        }

        @Override
        public List<String> paths() {
            return members.stream().flatMap(member -> member.paths().stream()).toList();
        }
    }

    private static final class OperatorRule<T> implements FilterQuery<T> {

        private final Operator operator;
        private final String text;
        private ResolvedPath resolved;

        OperatorRule(Operator operator, String text) {
            this.operator = operator;
            this.text = text;
        }

        @Override
        public void bind(PathModel paths) {
            resolved = paths.resolve(text);
        }

        @Override
        public List<String> paths() {
            return List.of(text);
        }

        @Override
        public Condition<T> read(String raw, Conversion conversion) {
            if (resolved == null) {
                throw new IllegalStateException("the rule is not bound to a declaration: " + text);
            }
            boolean textual = operator.equals(Operator.CONTAINS)
                    || operator.equals(Operator.STARTS_WITH)
                    || operator.equals(Operator.ENDS_WITH);
            Object value = textual ? raw : conversion.convert(raw, resolved.valueType());
            return new Comparison<>(resolved.dotPath(), operator, List.of(value));
        }
    }
}
