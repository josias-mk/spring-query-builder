package io.github.josiasmk.querybuilder.filter;

import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.condition.Or;
import io.github.josiasmk.querybuilder.condition.Quantified;
import io.github.josiasmk.querybuilder.condition.Quantifier;
import io.github.josiasmk.querybuilder.conversion.Conversion;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import java.time.temporal.Temporal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import io.github.josiasmk.querybuilder.path.Kind;
import io.github.josiasmk.querybuilder.path.ResolvedPath;
import java.util.regex.Pattern;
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
            Map.entry("ends", Operator.ENDS_WITH),
            Map.entry("exact", Operator.EXACT));

    private static final Set<Operator> TEXT = Set.of(
            Operator.IS, Operator.IS_NOT, Operator.IN, Operator.CONTAINS, Operator.STARTS_WITH, Operator.ENDS_WITH,
            Operator.IS_EMPTY, Operator.EXACT);
    private static final Set<Operator> COMPARABLE = Set.of(
            Operator.IS, Operator.IS_NOT, Operator.IN, Operator.GREATER_THAN, Operator.AT_LEAST, Operator.LESS_THAN,
            Operator.AT_MOST, Operator.BETWEEN, Operator.IS_EMPTY);
    private static final Set<Operator> OTHER = Set.of(Operator.IS, Operator.IS_NOT, Operator.IN, Operator.IS_EMPTY);
    private static final List<String> QUANTIFIERS = List.of("some", "none", "every");

    private final String name;
    private final String path;
    private final Class<?> type;
    private final Set<Operator> allowed;
    private final String separator;
    private final boolean throughList;
    private final boolean onValues;

    private FieldFilter(
            String name, String path, Class<?> type, Set<Operator> allowed, String separator, boolean throughList, boolean onValues) {
        this.name = name;
        this.path = path;
        this.type = type;
        this.allowed = allowed;
        this.separator = separator;
        this.throughList = throughList;
        this.onValues = onValues;
    }

    public static <T> FieldFilter<T> of(String name, ResolvedPath property, FilterOption... options) {
        Class<?> type = property.valueType();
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
        return new FieldFilter<>(name, property.dotPath(), type, allowed, separator,
                property.crossesAList(), property.leaf().kind() == Kind.ELEMENTS);
    }

    @Override
    public Condition<T> read(String quantifier, String operator, List<String> values, Conversion conversion) {
        if (quantifier.isEmpty()) {
            if (throughList) {
                throw new UnknownParameterException(
                        "filter[" + name + "]" + (operator.isEmpty() ? "" : "[" + operator + "]"), QUANTIFIERS);
            }
            return read(operator, values, conversion);
        }
        Quantifier chosen = Quantifier.of(quantifier);
        if (chosen == null || !throughList) {
            throw new UnknownParameterException("filter[" + name + "][" + quantifier + "]", throughList ? QUANTIFIERS : List.of());
        }
        if (onValues && operator.equals("null")) {
            throw new UnknownParameterException("filter[" + name + "][" + quantifier + "][null]",
                    allowedCodes().stream().filter(code -> !code.equals("null")).toList());
        }
        if (chosen == Quantifier.SOME) {
            return read(operator, values, conversion);
        }
        return new Quantified<>(chosen, path, read(operator, values, conversion));
    }

    private static Set<Operator> standard(Class<?> type) {
        Class<?> wrapped = ClassUtils.resolvePrimitiveIfNecessary(type);
        if (String.class.equals(wrapped)) {
            return TEXT;
        }
        if (Number.class.isAssignableFrom(wrapped) || Temporal.class.isAssignableFrom(wrapped)
                || java.util.Date.class.isAssignableFrom(wrapped)) {
            return COMPARABLE;
        }
        return OTHER;
    }

    @Override
    public List<Class<?>> valueTypes() {
        return List.of(type);
    }

    @Override
    public FilterDescription describe() {
        return new FilterDescription(name, allowedCodes().stream().sorted().toList(), throughList);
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
    @SuppressWarnings("unchecked")
    public Condition<T> read(String code, List<String> values, Conversion conversion) {
        Operator operator = operator(code);
        if (operator.equals(Operator.IS) || operator.equals(Operator.IN)) {
            List<Object> converted = new ArrayList<>();
            for (String part : parts(values)) {
                converted.add(convert(part, conversion));
            }
            Operator effective = operator.equals(Operator.IN) || converted.size() > 1 ? Operator.IN : Operator.IS;
            return new Comparison<>(path, effective, converted);
        }
        if (operator.equals(Operator.EXACT)) {
            List<Object> converted = new ArrayList<>();
            for (String part : parts(values)) {
                converted.add(convert(part, conversion));
            }
            return new Comparison<>(path, operator, converted);
        }
        if (operator.equals(Operator.BETWEEN)) {
            List<String> parts = split(values);
            if (parts.size() != 2) {
                throw new InvalidFilterValueException(name, "expected two values: from,to");
            }
            Object from = convert(parts.get(0), conversion);
            Object to = convert(parts.get(1), conversion);
            if (from instanceof Comparable<?> && ((Comparable<Object>) from).compareTo(to) > 0) {
                throw new InvalidFilterValueException(name, "expected from before to: " + parts.get(0) + "," + parts.get(1));
            }
            return new Comparison<>(path, operator, List.of(from, to));
        }
        if (operator.equals(Operator.IS_EMPTY)) {
            Boolean empty = convertTo(Boolean.class, only(values), conversion);
            return new Comparison<>(path, empty ? Operator.IS_EMPTY : Operator.IS_NOT_EMPTY, List.of());
        }
        if (operator.equals(Operator.CONTAINS) || operator.equals(Operator.STARTS_WITH) || operator.equals(Operator.ENDS_WITH)) {
            return anyOf(operator, parts(values));
        }
        if (operator.equals(Operator.IS_NOT)) {
            List<Object> excluded = new ArrayList<>();
            for (String part : parts(values)) {
                excluded.add(convert(part, conversion));
            }
            return new Comparison<>(path, operator, excluded);
        }
        return new Comparison<>(path, operator, List.of(convert(only(values), conversion)));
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
            return values;
        }
        List<String> parts = new ArrayList<>();
        for (String value : values) {
            for (String part : value.split(Pattern.quote(separator))) {
                parts.add(part.strip());
            }
        }
        return parts;
    }

    private List<String> parts(List<String> values) {
        List<String> parts = split(values).stream().filter(part -> !part.isEmpty()).toList();
        if (parts.isEmpty()) {
            throw new InvalidFilterValueException(name, "no value between the separators");
        }
        return parts;
    }

    private String only(List<String> values) {
        if (values.size() != 1) {
            throw new InvalidFilterValueException(name, "expected one value");
        }
        return values.get(0);
    }

    private Object convert(String raw, Conversion conversion) {
        return convertTo(type, raw, conversion);
    }

    private <V> V convertTo(Class<V> target, String raw, Conversion conversion) {
        try {
            return conversion.convert(raw, target);
        } catch (IllegalArgumentException e) {
            throw new InvalidFilterValueException(name, e.getMessage());
        }
    }
}
