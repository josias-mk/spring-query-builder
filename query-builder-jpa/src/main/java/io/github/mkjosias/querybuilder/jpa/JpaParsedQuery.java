package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.condition.And;
import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.condition.Native;
import io.github.mkjosias.querybuilder.computed.Computed;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.FetchParent;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.query.QueryUtils;

public final class JpaParsedQuery<T> {

    private final ParsedQuery<T> parsed;
    private final CriteriaTranslator<T> translator;

    JpaParsedQuery(ParsedQuery<T> parsed, CriteriaTranslator<T> translator) {
        this.parsed = parsed;
        this.translator = translator;
    }

    @SuppressWarnings("unchecked")
    public Specification<T> where() {
        Specification<T> filters = parsed.condition()
                .map(condition -> condition.accept(translator))
                .orElseGet(Specification::unrestricted);
        Specification<T> fetches = (root, query, cb) -> {
            if (root.getJavaType().equals(query.getResultType())) {
                for (Include<T> include : parsed.includes()) {
                    if (include.custom() instanceof JpaIncludeQuery<?> rule) {
                        ((JpaIncludeQuery<T>) rule).fetch(root, cb);
                    } else {
                        fetch(root, include.path());
                    }
                    if (include.list()) {
                        query.distinct(true);
                    }
                }
                if (!parsed.customSorts().isEmpty()) {
                    query.orderBy(orders(root, cb));
                }
            }
            return null;
        };
        return filters.and(fetches);
    }

    public <R> R withHibernateFilters(EntityManager entityManager, Supplier<R> reading) {
        List<HibernateFilterRequest<?>> requests = new ArrayList<>();
        parsed.condition().ifPresent(condition -> collect(condition, requests));
        return requests.isEmpty() ? reading.get() : HibernateFilters.run(requests, entityManager, reading);
    }

    private static void collect(Condition<?> condition, List<HibernateFilterRequest<?>> requests) {
        if (condition instanceof And<?> and) {
            collect(and.left(), requests);
            collect(and.right(), requests);
        } else if (condition instanceof Native<?> nativeCondition
                && nativeCondition.payload() instanceof HibernateFilterRequest<?> request) {
            requests.add(request);
        }
    }

    @SuppressWarnings("unchecked")
    public List<jakarta.persistence.criteria.Order> orders(Root<T> root, CriteriaBuilder cb) {
        List<jakarta.persistence.criteria.Order> orders = new ArrayList<>();
        for (Sort.Order custom : parsed.customSorts()) {
            orders.add(((JpaSortQuery<T>) parsed.sortQueries().get(custom.getProperty())).order(root, cb, custom.isAscending()));
        }
        orders.addAll(QueryUtils.toOrders(parsed.sort(), root, cb));
        return orders;
    }

    public Sort sort() {
        return parsed.customSorts().isEmpty() ? parsed.sort() : Sort.unsorted();
    }

    public List<Include<T>> includes() {
        return parsed.includes();
    }

    public List<Selected> fields() {
        return parsed.fields();
    }

    public List<SelectedRelation> relationFields() {
        return parsed.relationFields();
    }

    public List<Selection<?>> selections(Root<T> root) {
        List<Selection<?>> selections = new ArrayList<>();
        for (Selected field : parsed.fields()) {
            selections.add(root.get(field.path()).alias(field.name()));
        }
        for (SelectedRelation relation : parsed.relationFields()) {
            From<?, ?> from = root;
            for (String segment : relation.path().split("\\.")) {
                from = join(from, segment);
            }
            for (Selected field : relation.fields()) {
                selections.add(from.get(field.path()).alias(relation.relation() + "." + field.name()));
            }
        }
        return selections;
    }

    public List<Computed> computed() {
        return parsed.computed();
    }

    public List<ComputedRelation> computedRelations() {
        return parsed.computedRelations();
    }

    public List<Selection<?>> computedSelections(Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return computedSelections(parsed.computed(), root, query, cb);
    }

    public <E> List<Selection<?>> computedSelections(
            ComputedRelation relation, Root<E> child, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return computedSelections(relation.computed(), child, query, cb);
    }

    @SuppressWarnings("unchecked")
    private static <E> List<Selection<?>> computedSelections(
            List<Computed> values, Root<E> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        List<Selection<?>> selections = new ArrayList<>();
        for (Computed computed : values) {
            if (!(computed.query() instanceof JpaComputedQuery<?> rule)) {
                throw new IllegalStateException("not a JPA computed query: " + computed.name());
            }
            selections.add(((JpaComputedQuery<E>) rule).compute(root, new JpaComputedContext(query, cb)).alias(computed.name()));
        }
        return selections;
    }

    private static From<?, ?> join(From<?, ?> parent, String attribute) {
        for (Join<?, ?> existing : parent.getJoins()) {
            if (existing.getAttribute().getName().equals(attribute)) {
                return existing;
            }
        }
        return parent.join(attribute, JoinType.LEFT);
    }

    private static void fetch(FetchParent<?, ?> root, String path) {
        FetchParent<?, ?> current = root;
        for (String segment : path.split("\\.")) {
            current = child(current, segment);
        }
    }

    private static FetchParent<?, ?> child(FetchParent<?, ?> parent, String attribute) {
        for (Fetch<?, ?> existing : parent.getFetches()) {
            if (existing.getAttribute().getName().equals(attribute)) {
                return existing;
            }
        }
        return parent.fetch(attribute, JoinType.LEFT);
    }
}
