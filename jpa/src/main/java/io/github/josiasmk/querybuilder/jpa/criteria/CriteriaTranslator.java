package io.github.josiasmk.querybuilder.jpa.criteria;

import io.github.josiasmk.querybuilder.condition.And;
import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.condition.ConditionVisitor;
import io.github.josiasmk.querybuilder.condition.Native;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.condition.Or;
import io.github.josiasmk.querybuilder.condition.Quantifier;
import io.github.josiasmk.querybuilder.jpa.JpaNative;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.metamodel.Bindable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
        map.put(Operator.IS, (cb, path, values) -> isText(path)
                ? cb.equal(lowered(cb, path), lowered(values).get(0))
                : cb.equal(path, values.get(0)));
        map.put(Operator.IS_NOT, (cb, path, values) -> cb.or(
                isText(path)
                        ? (values.size() == 1 ? cb.notEqual(lowered(cb, path), lowered(values).get(0))
                                : cb.not(lowered(cb, path).in(lowered(values))))
                        : (values.size() == 1 ? cb.notEqual(path, values.get(0)) : cb.not(path.in(values))),
                cb.isNull(path)));
        map.put(Operator.IN, (cb, path, values) -> isText(path) ? lowered(cb, path).in(lowered(values)) : path.in(values));
        map.put(Operator.EXACT, (cb, path, values) -> values.size() == 1 ? cb.equal(path, values.get(0)) : path.in(values));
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
            Root<T> own = subquery.from(root.getModel().getJavaType());
            Path<?> target = Paths.resolveRow(own, path, onElements);
            subquery.select(cb.literal(1)).where(cb.equal(own, root), translation.apply(cb, target, values));
            return cb.exists(subquery);
        };
    }

    public Specification<T> conjunction(Condition<T> condition) {
        List<Condition<T>> terms = new ArrayList<>();
        flatten(condition, terms);
        List<Comparison<T>> comparisons = new ArrayList<>();
        Specification<T> others = Specification.unrestricted();
        for (Condition<T> term : terms) {
            if (term instanceof Comparison<T> comparison) {
                comparisons.add(comparison);
            } else {
                others = others.and(term.accept(this));
            }
        }
        return comparisons.isEmpty() ? others : others.and(sharingLists(comparisons));
    }

    private static <E> void flatten(Condition<E> condition, List<Condition<E>> terms) {
        if (condition instanceof And<E> and) {
            flatten(and.left(), terms);
            flatten(and.right(), terms);
        } else {
            terms.add(condition);
        }
    }

    private static boolean emptiness(Operator operator) {
        return Operator.IS_EMPTY.equals(operator) || Operator.IS_NOT_EMPTY.equals(operator);
    }

    private Specification<T> sharingLists(List<Comparison<T>> comparisons) {
        for (Comparison<T> comparison : comparisons) {
            if (!translations.containsKey(comparison.operator())) {
                throw new UnsupportedOperationException("operator not supported by JPA: " + comparison.operator().name());
            }
        }
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Map<String, List<Comparison<T>>> byList = new LinkedHashMap<>();
            for (Comparison<T> comparison : comparisons) {
                String list = Paths.listOf(root, comparison.path(), emptiness(comparison.operator()));
                if (list == null) {
                    predicates.add(alone(comparison).toPredicate(root, query, cb));
                } else {
                    byList.computeIfAbsent(list, name -> new ArrayList<>()).add(comparison);
                }
            }
            for (List<Comparison<T>> group : byList.values()) {
                if (group.size() == 1) {
                    predicates.add(alone(group.get(0)).toPredicate(root, query, cb));
                    continue;
                }
                Subquery<Integer> subquery = query.subquery(Integer.class);
                Root<T> own = subquery.from(root.getModel().getJavaType());
                List<Predicate> sameRow = new ArrayList<>();
                sameRow.add(cb.equal(own, root));
                for (Comparison<T> comparison : group) {
                    boolean onElements = !emptiness(comparison.operator()) && Paths.endsOnValues(root, comparison.path());
                    Path<?> target = Paths.resolveRow(own, comparison.path(), onElements);
                    sameRow.add(translations.get(comparison.operator()).apply(cb, target, comparison.values()));
                }
                subquery.select(cb.literal(1)).where(sameRow.toArray(new Predicate[0]));
                predicates.add(cb.exists(subquery));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Specification<T> alone(Comparison<T> comparison) {
        return comparison(comparison.path(), comparison.operator(), comparison.values());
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
    public Specification<T> quantified(Quantifier quantifier, String path, Condition<?> condition) {
        Condition<T> inner = (Condition<T>) condition;
        return (root, query, cb) -> {
            String list = Paths.listOf(root, path, false);
            if (list == null) {
                throw new IllegalStateException("'" + path + "' goes through no relation or collection that JPA maps");
            }
            Subquery<Long> matching = query.subquery(Long.class);
            Root<T> matchingRoot = matching.from(root.getModel().getJavaType());
            Paths.resolveRow(matchingRoot, list, true);
            matching.select(cb.count(cb.literal(1))).where(cb.equal(matchingRoot, root), rowPredicate(inner, matchingRoot, cb));
            if (quantifier == Quantifier.NONE) {
                return cb.equal(matching, 0L);
            }
            Subquery<Long> every = query.subquery(Long.class);
            Root<T> everyRoot = every.from(root.getModel().getJavaType());
            Paths.resolveRow(everyRoot, list, true);
            every.select(cb.count(cb.literal(1))).where(cb.equal(everyRoot, root));
            return cb.equal(matching, every);
        };
    }

    private Predicate rowPredicate(Condition<T> condition, Root<T> correlated, CriteriaBuilder cb) {
        if (condition instanceof Comparison<T> comparison) {
            Translation translation = translations.get(comparison.operator());
            if (translation == null) {
                throw new UnsupportedOperationException("operator not supported by JPA: " + comparison.operator().name());
            }
            boolean onElements = !emptiness(comparison.operator()) && Paths.endsOnValues(correlated, comparison.path());
            Path<?> target = onElements
                    ? Paths.resolveElements(correlated, comparison.path())
                    : Paths.resolve(correlated, comparison.path());
            return translation.apply(cb, target, comparison.values());
        }
        if (condition instanceof And<T> and) {
            return cb.and(rowPredicate(and.left(), correlated, cb), rowPredicate(and.right(), correlated, cb));
        }
        if (condition instanceof Or<T> or) {
            return cb.or(rowPredicate(or.left(), correlated, cb), rowPredicate(or.right(), correlated, cb));
        }
        throw new UnsupportedOperationException("a condition on every or no row of a list must compare fields: " + condition);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Specification<T> nativeCondition(Native<?> condition) {
        if (condition instanceof JpaNative<?> own) {
            return (Specification<T>) own.specification();
        }
        throw new UnsupportedOperationException("JPA cannot read a native condition of " + condition.getClass().getName());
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
        String escaped = value.toString().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return cb.like(cb.lower(path.as(String.class)), before + escaped + after, '\\');
    }

    private static boolean isText(Expression<?> path) {
        if (!String.class.equals(path.getJavaType())) {
            return false;
        }
        if (path instanceof Path<?> typed
                && typed.getModel() instanceof jakarta.persistence.metamodel.Attribute<?, ?> attribute
                && attribute.getJavaMember() instanceof java.lang.reflect.AnnotatedElement member) {
            return !member.isAnnotationPresent(jakarta.persistence.Lob.class);
        }
        return true;
    }

    private static Expression<String> lowered(CriteriaBuilder cb, Expression<?> path) {
        return cb.lower(path.as(String.class));
    }

    private static List<String> lowered(List<?> values) {
        return values.stream().map(value -> value.toString().toLowerCase(Locale.ROOT)).toList();
    }
}
