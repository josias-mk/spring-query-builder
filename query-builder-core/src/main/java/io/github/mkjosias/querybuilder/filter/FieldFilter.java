package io.github.mkjosias.querybuilder.filter;

import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.condition.Or;
import io.github.mkjosias.querybuilder.conversion.Conversion;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.core.PropertyPath;
import org.springframework.util.ClassUtils;

public final class FieldFilter<T> implements Filter<T> {

    private static final Map<String, Operator> CODES = Map.ofEntries(
            Map.entry("eq", Operator.IS),
            Map.entry("ne", Operator.IS_NOT),
            Map.entry("in", Operator.IN),
            Map.entry("gt", Operator.GREATER_THAN),
            Map.entry("gte", Operator.AT_LEAST),
            Map.entry("lt", Operator.LESS_THAN),
            Map.entry("lte", Operator.AT_MOST),
            Map.entry("between", Operator.BETWEEN),
            Map.entry("null", Operator.IS_EMPTY),
            Map.entry("contains", Operator.CONTAINS),
            Map.entry("starts", Operator.STARTS_WITH),
            Map.entry("ends", Operator.ENDS_WITH));

    private static final Set<Operator> TEXT = Set.of(
            Operator.IS, Operator.IS_NOT, Operator.IN, Operator.CONTAINS, Operator.STARTS_WITH, Operator.ENDS_WITH,
            Operator.IS_EMPTY);
    private static final Set<Operator> COMPARABLE = Set.of(
            Operator.IS, Operator.IS_NOT, Operator.IN, Operator.GREATER_THAN, Operator.AT_LEAST, Operator.LESS_THAN,
            Operator.AT_MOST, Operator.BETWEEN, Operator.IS_EMPTY);
    private static final Set<Operator> OTHER = Set.of(Operator.IS, Operator.IS_NOT, Operator.IN, Operator.IS_EMPTY);

    private final String name;
    private final String path;
    private final Class<?> type;
    private final Set<Operator> allowed;
    private final String separator;

    private FieldFilter(String name, String path, Class<?> type, Set<Operator> allowed, String separator) {
        this.name = name;
        this.path = path;
        this.type = type;
        this.allowed = allowed;
        this.separator = separator;
    }

    public static <T> FieldFilter<T> of(String name, PropertyPath property, FilterOption... options) {
        Class<?> type = property.getLeafType();
        Set<Operator> standard = standard(type);
        Set<Operator> allowed = standard;
        String separator = ",";
        for (FilterOption option : options) {
            if (option instanceof FilterOption.Operators given) {
                for (Operator operator : given.operators()) {
                    if (!standard.contains(operator)) {
                        throw new IllegalArgumentException("operator " + operator.name() + " is not allowed on "
                                + type.getSimpleName() + " in filter " + name);
                    }
                }
                Set<Operator> restricted = new LinkedHashSet<>(given.operators());
                restricted.add(Operator.IS);
                allowed = Set.copyOf(restricted);
            } else if (option instanceof FilterOption.Separator given) {
                separator = given.value();
            }
        }
        return new FieldFilter<>(name, property.toDotPath(), type, allowed, separator);
    }

    private static Set<Operator> standard(Class<?> type) {
        Class<?> wrapped = ClassUtils.resolvePrimitiveIfNecessary(type);
        if (String.class.equals(wrapped)) {
            return TEXT;
        }
        if (Number.class.isAssignableFrom(wrapped) || Temporal.class.isAssignableFrom(wrapped)) {
            return COMPARABLE;
        }
        return OTHER;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<String> paths() {
        return List.of(path);
    }

    @Override
    public Condition<T> read(String code, List<String> values, Conversion conversion) {
        Operator operator = operator(code);
        if (operator.equals(Operator.IS) || operator.equals(Operator.IN)) {
            List<Object> converted = new ArrayList<>();
            for (String part : split(values)) {
                converted.add(convert(part, conversion));
            }
            Operator effective = operator.equals(Operator.IN) || converted.size() > 1 ? Operator.IN : Operator.IS;
            return new Comparison<>(path, effective, converted);
        }
        if (operator.equals(Operator.BETWEEN)) {
            List<String> parts = split(values);
            if (parts.size() != 2) {
                throw new InvalidFilterValueException(name, "expected two values: from,to");
            }
            return new Comparison<>(path, operator, List.of(convert(parts.get(0), conversion), convert(parts.get(1), conversion)));
        }
        if (operator.equals(Operator.IS_EMPTY)) {
            String flag = last(values);
            if ("true".equals(flag)) {
                return new Comparison<>(path, Operator.IS_EMPTY, List.of());
            }
            if ("false".equals(flag)) {
                return new Comparison<>(path, Operator.IS_NOT_EMPTY, List.of());
            }
            throw new InvalidFilterValueException(name, "expected true or false");
        }
        if (operator.equals(Operator.CONTAINS) || operator.equals(Operator.STARTS_WITH) || operator.equals(Operator.ENDS_WITH)) {
            return anyOf(operator, split(values));
        }
        return new Comparison<>(path, operator, List.of(convert(last(values), conversion)));
    }

    private Condition<T> anyOf(Operator operator, List<String> parts) {
        Condition<T> result = new Comparison<>(path, operator, List.of(parts.get(0)));
        for (String part : parts.subList(1, parts.size())) {
            result = new Or<>(result, new Comparison<>(path, operator, List.of(part)));
        }
        return result;
    }

    private Operator operator(String code) {
        if (code.isEmpty()) {
            return Operator.IS;
        }
        Operator operator = CODES.get(code);
        if (operator == null || !allowed.contains(operator)) {
            throw new UnknownParameterException("filter[" + name + "][" + code + "]", allowedCodes());
        }
        return operator;
    }

    private List<String> allowedCodes() {
        return CODES.entrySet().stream()
                .filter(entry -> allowed.contains(entry.getValue()))
                .map(Map.Entry::getKey)
                .toList();
    }

    private List<String> split(List<String> values) {
        if (separator.isEmpty()) {
            return List.of(last(values));
        }
        List<String> parts = new ArrayList<>();
        for (String value : values) {
            parts.addAll(List.of(value.split(Pattern.quote(separator))));
        }
        return parts;
    }

    private static String last(List<String> values) {
        return values.get(values.size() - 1);
    }

    private Object convert(String raw, Conversion conversion) {
        try {
            return conversion.convert(raw, type);
        } catch (IllegalArgumentException e) {
            throw new InvalidFilterValueException(name, e.getMessage());
        }
    }
}
