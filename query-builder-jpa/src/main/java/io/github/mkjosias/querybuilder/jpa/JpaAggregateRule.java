package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.filter.PropertyPaths;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigInteger;
import java.util.List;
import java.util.Objects;
import org.springframework.data.core.PropertyPath;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.util.ClassUtils;

public final class JpaAggregateRule<T> implements JpaValueRule<T> {

    enum Function {
        COUNT,
        SUM,
        MIN,
        MAX,
        AVG,
        EXISTS
    }

    private final Function function;
    private final String path;
    private final PredicateSpecification<?> condition;
    private boolean attribute;
    private Class<?> leaf = Object.class;

    JpaAggregateRule(Function function, String path, PredicateSpecification<?> condition) {
        this.function = function;
        this.path = Objects.requireNonNull(path, "path");
        this.condition = condition;
    }

    public JpaAggregateRule<T> where(PredicateSpecification<?> condition) {
        return new JpaAggregateRule<>(function, path, Objects.requireNonNull(condition, "condition"));
    }

    @Override
    public List<String> paths() {
        return List.of(path);
    }

    @Override
    public void bind(Class<?> type) {
        PropertyPath resolved = PropertyPaths.resolve(type, path);
        PropertyPath last = resolved.stream().reduce((first, second) -> second).orElse(resolved);
        Class<?> leafType = ClassUtils.resolvePrimitiveIfNecessary(resolved.getLeafType());
        boolean basic = PropertyPaths.isBasic(last);
        boolean elements = last.isCollection() && PropertyPaths.isBasicType(leafType);
        boolean onColumn = function != Function.COUNT && function != Function.EXISTS;
        if (onColumn && !basic && !elements) {
            throw new IllegalArgumentException(function.name().toLowerCase() + " needs an attribute, not a relation: " + path);
        }
        if (basic && !resolved.hasNext()) {
            throw new IllegalArgumentException(function.name().toLowerCase() + " needs a path through a relation: " + path);
        }
        if ((function == Function.SUM || function == Function.AVG) && !Number.class.isAssignableFrom(leafType)) {
            throw new IllegalArgumentException(function.name().toLowerCase() + " needs a number: " + path);
        }
        this.attribute = basic;
        this.leaf = leafType;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Expression<?> value(Root<T> root, JpaValueContext context) {
        CriteriaBuilder cb = context.builder();
        String[] segments = path.split("\\.");
        int joins = attribute ? segments.length - 1 : segments.length;
        Subquery subquery = context.query().subquery(resultType());
        From<?, ?> from = subquery.correlate(root);
        for (int i = 0; i < joins; i++) {
            from = from.join(segments[i]);
        }
        Expression target = attribute ? from.get(segments[segments.length - 1]) : from;
        Expression selected =
                switch (function) {
                    case COUNT -> cb.count(target);
                    case SUM -> sum(cb, target);
                    case MIN -> cb.least(target);
                    case MAX -> cb.greatest(target);
                    case AVG -> cb.avg(target);
                    case EXISTS -> cb.literal(1L);
                };
        subquery.select(selected);
        if (condition != null) {
            subquery.where(((PredicateSpecification) condition).toPredicate(from, cb));
        }
        return function == Function.EXISTS ? cb.exists(subquery) : subquery;
    }

    private Class<?> resultType() {
        return switch (function) {
            case COUNT, EXISTS -> Long.class;
            case AVG -> Double.class;
            case SUM -> sumType();
            case MIN, MAX -> leaf;
        };
    }

    private Class<?> sumType() {
        if (Integer.class.equals(leaf) || Short.class.equals(leaf) || Byte.class.equals(leaf) || Long.class.equals(leaf)) {
            return Long.class;
        }
        if (Float.class.equals(leaf) || Double.class.equals(leaf)) {
            return Double.class;
        }
        return leaf;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Expression sum(CriteriaBuilder cb, Expression target) {
        Class<?> type = sumType();
        if (Long.class.equals(type)) {
            return cb.sumAsLong(target);
        }
        if (Double.class.equals(type)) {
            return cb.sumAsDouble(target);
        }
        return cb.sum(target);
    }
}
