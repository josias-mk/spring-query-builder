package io.github.mkjosias.querybuilder.declaration;

import io.github.mkjosias.querybuilder.condition.Native;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.filter.FilterQuery;
import java.io.Serializable;
import java.lang.invoke.SerializedLambda;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.core.GenericTypeResolver;

public final class ValueFilter<T, V> {

    public record Check<V>(Predicate<V> rule, String message) {

        public Check {
            Objects.requireNonNull(rule, "rule");
            Objects.requireNonNull(message, "message");
        }
    }

    public record Query<T, V>(Object lambda, Class<?> contract, Function<V, Native<T>> condition,
            Function<String, V> ownConversion, Consumer<V> ownValidation) {

        public Query {
            Objects.requireNonNull(lambda, "lambda");
            Objects.requireNonNull(contract, "contract");
            Objects.requireNonNull(condition, "condition");
            Objects.requireNonNull(ownConversion, "ownConversion");
            Objects.requireNonNull(ownValidation, "ownValidation");
        }
    }

    private final String name;
    private final Query<T, V> query;
    private final Function<String, V> converter;
    private final List<Check<V>> checks;

    public ValueFilter(String name, Query<T, V> query, Function<String, V> converter, List<Check<V>> checks) {
        this.name = Objects.requireNonNull(name, "name");
        this.query = Objects.requireNonNull(query, "query");
        this.converter = converter;
        this.checks = List.copyOf(checks);
    }

    public FilterQuery<T> filterQuery() {
        boolean ownConversion = converter == null && convertsItself();
        Class<?> type = converter == null && !ownConversion ? valueType() : null;
        if (converter == null && !ownConversion && (type == null || type == Object.class)) {
            throw new IllegalStateException("filter " + name
                    + ": the type of the value is unknown: write it in the lambda, (LocalDate date) -> …, or give convert(…)");
        }
        return new FilterQuery<>() {
            @Override
            public Native<T> read(String raw, Conversion conversion) {
                return query.condition().apply(checked(ValueFilter.this.read(raw, conversion, type)));
            }

            @Override
            public List<Class<?>> valueTypes() {
                return type == null ? List.of() : List.of(type);
            }
        };
    }

    @SuppressWarnings("unchecked")
    private V read(String raw, Conversion conversion, Class<?> type) {
        try {
            if (converter != null) {
                return converter.apply(raw);
            }
            if (type == null) {
                return query.ownConversion().apply(raw);
            }
            return (V) conversion.convert(raw, type);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("unreadable value: " + raw, e);
        }
    }

    private V checked(V value) {
        query.ownValidation().accept(value);
        for (Check<V> check : checks) {
            if (!check.rule().test(value)) {
                throw new IllegalArgumentException(check.message());
            }
        }
        return value;
    }

    private boolean convertsItself() {
        try {
            return query.lambda().getClass().getMethod("convert", String.class).getDeclaringClass() != query.contract();
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private Class<?> valueType() {
        Object lambda = query.lambda();
        if (lambda instanceof Serializable && lambda.getClass().isSynthetic()) {
            return lambdaValueType(lambda);
        }
        Class<?>[] arguments = GenericTypeResolver.resolveTypeArguments(lambda.getClass(), query.contract());
        return arguments == null ? null : arguments[arguments.length - 1];
    }

    private static Class<?> lambdaValueType(Object lambda) {
        try {
            Method replace = lambda.getClass().getDeclaredMethod("writeReplace");
            replace.setAccessible(true);
            SerializedLambda serialized = (SerializedLambda) replace.invoke(lambda);
            String signature = serialized.getImplMethodSignature();
            String parameters = signature.substring(signature.indexOf('(') + 1, signature.indexOf(')'));
            String last = null;
            int index = 0;
            while (index < parameters.length()) {
                int start = index;
                while (parameters.charAt(index) == '[') {
                    index++;
                }
                if (parameters.charAt(index) == 'L') {
                    index = parameters.indexOf(';', index);
                }
                index++;
                last = parameters.substring(start, index);
            }
            if (last == null || !last.startsWith("L")) {
                return null;
            }
            String className = last.substring(1, last.length() - 1).replace('/', '.');
            return Class.forName(className, false, lambda.getClass().getClassLoader());
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
