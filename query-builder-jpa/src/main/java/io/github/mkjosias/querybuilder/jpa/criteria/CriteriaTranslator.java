package io.github.mkjosias.querybuilder.jpa.criteria;

import io.github.mkjosias.querybuilder.condition.ConditionVisitor;
import io.github.mkjosias.querybuilder.condition.Operator;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.metamodel.Bindable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

public final class CriteriaTranslator<T> implements ConditionVisitor<Specification<T>> {

    @FunctionalInterface
    public interface Translation {
        Predicate apply(CriteriaBuilder builder, Expression<?> path, List<?> values);
    }

    private final Map<Operator, Translation> translations;

    public CriteriaTranslator(Map<Operator, Translation> translations) {
        this.translations = Map.copyOf(translations);
    }

    public static <T> CriteriaTranslator<T> standard() {
        return new CriteriaTranslator<>(standardTranslations());
    }

    public static Map<Operator, Translation> standardTranslations() {
        Map<Operator, Translation> map = new HashMap<>();
        map.put(Operator.IS, (cb, path, values) -> cb.equal(path, values.get(0)));
        map.put(Operator.IS_NOT, (cb, path, values) -> cb.notEqual(path, values.get(0)));
        map.put(Operator.IN, (cb, path, values) -> path.in(values));
        map.put(Operator.GREATER_THAN, CriteriaTranslator::greaterThan);
        map.put(Operator.LESS_THAN, CriteriaTranslator::lessThan);
        map.put(Operator.STARTS_WITH, (cb, path, values) -> like(cb, path, values.get(0), "", "%"));
        map.put(Operator.ENDS_WITH, (cb, path, values) -> like(cb, path, values.get(0), "%", ""));
        map.put(Operator.AT_LEAST, CriteriaTranslator::atLeast);
        map.put(Operator.AT_MOST, CriteriaTranslator::atMost);
        map.put(Operator.BETWEEN, CriteriaTranslator::between);
        map.put(Operator.IS_EMPTY, CriteriaTranslator::isEmpty);
        map.put(Operator.IS_NOT_EMPTY, CriteriaTranslator::isNotEmpty);
        map.put(Operator.CONTAINS, (cb, path, values) -> like(cb, path, values.get(0), "%", "%"));
        return map;
    }

    @Override
    public Specification<T> comparison(String path, Operator operator, List<?> values) {
        Translation translation = translations.get(operator);
        if (translation == null) {
            throw new UnsupportedOperationException("operator not supported by JPA: " + operator.name());
        }
        return (root, query, cb) -> {
            boolean emptiness = Operator.IS_EMPTY.equals(operator) || Operator.IS_NOT_EMPTY.equals(operator);
            boolean onElements = !emptiness && Paths.endsOnValues(root, path);
            if (!onElements && !Paths.crossesAList(root, path)) {
                return translation.apply(cb, Paths.resolve(root, path), values);
            }
            Subquery<Integer> subquery = query.subquery(Integer.class);
            Root<T> correlated = subquery.correlate(root);
            Path<?> target = onElements ? Paths.resolveElements(correlated, path) : Paths.resolve(correlated, path);
            subquery.select(cb.literal(1)).where(translation.apply(cb, target, values));
            return cb.exists(subquery);
        };
    }

    @Override
    public Specification<T> and(Specification<T> left, Specification<T> right) {
        return left.and(right);
    }

    @Override
    public Specification<T> or(Specification<T> left, Specification<T> right) {
        return left.or(right);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Specification<T> nativeCondition(Object payload) {
        if (payload instanceof Specification<?> specification) {
            return (Specification<T>) specification;
        }
        throw new UnsupportedOperationException("JPA cannot read a native condition of " + payload.getClass().getName());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate atLeast(CriteriaBuilder cb, Expression<?> path, List<?> values) {
        return cb.greaterThanOrEqualTo((Expression<Comparable>) path, (Comparable) values.get(0));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate atMost(CriteriaBuilder cb, Expression<?> path, List<?> values) {
        return cb.lessThanOrEqualTo((Expression<Comparable>) path, (Comparable) values.get(0));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate between(CriteriaBuilder cb, Expression<?> path, List<?> values) {
        return cb.between((Expression<Comparable>) path, (Comparable) values.get(0), (Comparable) values.get(1));
    }

    @SuppressWarnings("unchecked")
    private static Predicate isEmpty(CriteriaBuilder cb, Expression<?> path, List<?> values) {
        if (path instanceof jakarta.persistence.criteria.Path<?> typed
                && typed.getModel().getBindableType() == Bindable.BindableType.PLURAL_ATTRIBUTE) {
            return cb.isEmpty((Expression<java.util.Collection<?>>) (Expression<?>) path);
        }
        return cb.isNull(path);
    }

    @SuppressWarnings("unchecked")
    private static Predicate isNotEmpty(CriteriaBuilder cb, Expression<?> path, List<?> values) {
        if (path instanceof jakarta.persistence.criteria.Path<?> typed
                && typed.getModel().getBindableType() == Bindable.BindableType.PLURAL_ATTRIBUTE) {
            return cb.isNotEmpty((Expression<java.util.Collection<?>>) (Expression<?>) path);
        }
        return cb.isNotNull(path);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate greaterThan(CriteriaBuilder cb, Expression<?> path, List<?> values) {
        return cb.greaterThan((Expression<Comparable>) path, (Comparable) values.get(0));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate lessThan(CriteriaBuilder cb, Expression<?> path, List<?> values) {
        return cb.lessThan((Expression<Comparable>) path, (Comparable) values.get(0));
    }

    private static Predicate like(CriteriaBuilder cb, Expression<?> path, Object value, String before, String after) {
        String escaped = value.toString().toLowerCase()
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return cb.like(cb.lower(path.as(String.class)), before + escaped + after, '\\');
    }
}
