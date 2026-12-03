package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.condition.Native;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.declaration.CustomFilter;
import io.github.mkjosias.querybuilder.filter.FilterQuery;
import java.lang.invoke.SerializedLambda;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.core.GenericTypeResolver;

public final class JpaCustomFilter<T, V> implements CustomFilter<T> {

    private record Check<V>(Predicate<V> rule, String message) {}

    private final String name;
    private final JpaFilterQuery<T, V> query;
    private final Function<String, V> converter;
    private final List<Check<V>> checks;

    JpaCustomFilter(String name, JpaFilterQuery<T, V> query, Function<String, V> converter, List<Check<V>> checks) {
        this.name = Objects.requireNonNull(name, "name");
        this.query = Objects.requireNonNull(query, "query");
        this.converter = converter;
        this.checks = List.copyOf(checks);
    }

    public JpaCustomFilter<T, V> convert(Function<String, V> converter) {
        return new JpaCustomFilter<>(name, query, Objects.requireNonNull(converter, "converter"), checks);
    }

    public JpaCustomFilter<T, V> validate(Predicate<V> rule, String message) {
        List<Check<V>> more = new ArrayList<>(checks);
        more.add(new Check<>(Objects.requireNonNull(rule, "rule"), Objects.requireNonNull(message, "message")));
        return new JpaCustomFilter<>(name, query, converter, more);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public FilterQuery<T> query() {
        boolean ownConversion = converter == null && convertsItself();
        Class<?> type = converter == null && !ownConversion ? valueType() : null;
        if (converter == null && !ownConversion && (type == null || type == Object.class)) {
            throw new IllegalStateException("filter " + name
                    + ": the type of the value is unknown: write it in the lambda, (LocalDate date) -> …, or give convert(…)");
        }
        return (raw, conversion) -> new Native<T>(query.condition(checked(read(raw, conversion, type))));
    }

    @SuppressWarnings("unchecked")
    private V read(String raw, Conversion conversion, Class<?> type) {
        try {
            if (converter != null) {
                return converter.apply(raw);
            }
            if (type == null) {
                return query.convert(raw);
            }
            return (V) conversion.convert(raw, type);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("unreadable value: " + raw, e);
        }
    }

    private V checked(V value) {
        query.validate(value);
        for (Check<V> check : checks) {
            if (!check.rule().test(value)) {
                throw new IllegalArgumentException(check.message());
            }
        }
        return value;
    }

    private boolean convertsItself() {
        try {
            return query.getClass().getMethod("convert", String.class).getDeclaringClass() != JpaFilterQuery.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private Class<?> valueType() {
        if (query instanceof JpaFilterCondition<?, ?> && query.getClass().isSynthetic()) {
            return lambdaValueType();
        }
        Class<?>[] arguments = GenericTypeResolver.resolveTypeArguments(query.getClass(), JpaFilterQuery.class);
        return arguments == null ? null : arguments[1];
    }

    private Class<?> lambdaValueType() {
        try {
            Method replace = query.getClass().getDeclaredMethod("writeReplace");
            replace.setAccessible(true);
            SerializedLambda lambda = (SerializedLambda) replace.invoke(query);
            String signature = lambda.getImplMethodSignature();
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
            return Class.forName(className, false, query.getClass().getClassLoader());
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
