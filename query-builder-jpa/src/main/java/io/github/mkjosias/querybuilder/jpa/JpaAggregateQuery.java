package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.computed.Aggregation;
import io.github.mkjosias.querybuilder.computed.Aggregation.Function;
import io.github.mkjosias.querybuilder.path.PathModel;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.List;
import java.util.Objects;
import org.springframework.data.jpa.domain.PredicateSpecification;

public final class JpaAggregateQuery<T> implements JpaComputedQuery<T> {

    private final Function function;
    private final String path;
    private final PredicateSpecification<?> condition;
    private Aggregation aggregation;

    JpaAggregateQuery(Function function, String path, PredicateSpecification<?> condition) {
        this.function = function;
        this.path = Objects.requireNonNull(path, "path");
        this.condition = condition;
    }

    public JpaAggregateQuery<T> where(PredicateSpecification<?> condition) {
        return new JpaAggregateQuery<>(function, path, Objects.requireNonNull(condition, "condition"));
    }

    @Override
    public List<String> paths() {
        return List.of(path);
    }

    @Override
    public void bind(PathModel paths) {
        this.aggregation = Aggregation.check(function, paths.resolve(path));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Expression<?> compute(Root<T> root, JpaComputedContext context) {
        CriteriaBuilder cb = context.builder();
        String[] segments = path.split("\\.");
        boolean attribute = aggregation.onColumn();
        int joins = attribute ? segments.length - 1 : segments.length;
        Subquery subquery = context.query().subquery(aggregation.resultType());
        Root<T> own = subquery.from(root.getJavaType());
        From<?, ?> from = own;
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
        Predicate sameRow = cb.equal(own, root);
        subquery.where(condition == null
                ? sameRow
                : cb.and(sameRow, ((PredicateSpecification) condition).toPredicate(from, cb)));
        return function == Function.EXISTS ? cb.exists(subquery) : subquery;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Expression sum(CriteriaBuilder cb, Expression target) {
        Class<?> type = aggregation.sumType();
        if (Long.class.equals(type)) {
            return cb.sumAsLong(target);
        }
        if (Double.class.equals(type)) {
            return cb.sumAsDouble(target);
        }
        return cb.sum(target);
    }
}
