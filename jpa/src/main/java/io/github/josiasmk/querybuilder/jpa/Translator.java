package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.computed.Computed;
import io.github.josiasmk.querybuilder.computed.ComputedRelation;
import io.github.josiasmk.querybuilder.include.Include;
import io.github.josiasmk.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.josiasmk.querybuilder.select.Selected;
import io.github.josiasmk.querybuilder.select.SelectedRelation;
import io.github.josiasmk.querybuilder.sort.RequestedCustomSort;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.FetchParent;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.ManagedType;
import jakarta.persistence.metamodel.SingularAttribute;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.query.QueryUtils;
import org.springframework.util.ClassUtils;

public final class Translator<T> {

    private static final boolean HIBERNATE =
            ClassUtils.isPresent("org.hibernate.Hibernate", Translator.class.getClassLoader());

    private final BaseQuery<T> parsed;
    private final CriteriaTranslator<T> translator;
    private final List<String> primaryKey;

    private Translator(BaseQuery<T> parsed, CriteriaTranslator<T> translator, List<String> primaryKey) {
        this.parsed = parsed;
        this.translator = translator;
        this.primaryKey = primaryKey;
    }

    @SuppressWarnings("unchecked")
    public static <T> Translator<T> of(BaseQuery<T> query) {
        if (!(query.paths() instanceof JpaPathModel<?> model)) {
            throw new IllegalArgumentException("this query was not declared with Jpa.model(…)");
        }
        return new Translator<>(query, ((JpaPathModel<T>) model).translator(), model.primaryKey());
    }

    public Specification<T> filters() {
        return conditions().and(loading());
    }

    private Specification<T> loading() {
        return (root, query, cb) -> {
            if (HIBERNATE && root.getJavaType().equals(query.getResultType())) {
                IncludeLoading.arm(query, root.getJavaType(), parsed.includes());
            }
            return null;
        };
    }

    private Specification<T> conditions() {
        Specification<T> filters = parsed.condition()
                .map(translator::conjunction)
                .orElseGet(Specification::unrestricted);
        Specification<T> fetches = (root, query, cb) -> {
            if (root.getJavaType().equals(query.getResultType())) {
                for (Include<T> include : parsed.includes()) {
                    fetch(root, include.path());
                }
                if (!parsed.customSorts().isEmpty()) {
                    query.orderBy(orders(root, cb));
                }
            }
            return null;
        };
        return filters.and(fetches);
    }

    public Specification<T> specification() {
        Specification<T> ordering = (root, query, cb) -> {
            if (root.getJavaType().equals(query.getResultType())) {
                query.orderBy(orders(root, cb));
            }
            return null;
        };
        return conditions().and(ordering).and(loading());
    }

    @SuppressWarnings("unchecked")
    public List<jakarta.persistence.criteria.Order> orders(Root<T> root, CriteriaBuilder cb) {
        List<jakarta.persistence.criteria.Order> orders = new ArrayList<>();
        List<Sort.Order> ordinary = parsed.sort().toList();
        List<RequestedCustomSort> customs = parsed.customSorts();
        int next = 0;
        for (int position = 0; position <= ordinary.size(); position++) {
            while (next < customs.size() && customs.get(next).after() == position) {
                Sort.Order custom = customs.get(next++).order();
                orders.add(((JpaSortQuery<T>) parsed.sortQueries().get(custom.getProperty())).order(root, cb, custom.isAscending()));
            }
            if (position < ordinary.size()) {
                orders.addAll(QueryUtils.toOrders(Sort.by(ordinary.get(position)), root, cb));
            }
        }
        orders.addAll(QueryUtils.toOrders(tieBreak(parsed.sort()), root, cb));
        return orders;
    }

    public Sort sort() {
        return parsed.customSorts().isEmpty() ? parsed.sort().and(tieBreak(parsed.sort())) : Sort.unsorted();
    }

    private Sort tieBreak(Sort sort) {
        List<Sort.Order> missing = primaryKey.stream()
                .filter(attribute -> sort.getOrderFor(attribute) == null)
                .map(Sort.Order::asc)
                .toList();
        return Sort.by(missing);
    }

    public List<Selection<?>> selections(Root<T> root) {
        List<Selection<?>> selections = new ArrayList<>();
        for (Selected field : parsed.fields()) {
            selections.add(column(root, field.path()).alias(field.name()));
        }
        for (SelectedRelation relation : parsed.relationFields()) {
            From<?, ?> from = root;
            for (String segment : relation.path().split("\\.")) {
                from = join(from, segment);
            }
            for (Selected field : relation.fields()) {
                selections.add(column(from, field.path()).alias(relation.relation() + "." + field.name()));
            }
        }
        return selections;
    }

    private static Path<?> column(Path<?> start, String dotPath) {
        Path<?> path = start;
        for (String segment : dotPath.split("\\.")) {
            path = path.get(segment);
        }
        return path;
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

    private static void fetch(Root<?> root, String path) {
        FetchParent<?, ?> current = root;
        ManagedType<?> type = root.getModel();
        for (String segment : path.split("\\.")) {
            Attribute<?, ?> attribute = type.getAttribute(segment);
            if (attribute.isCollection() || !(attribute instanceof SingularAttribute<?, ?> single)
                    || !(single.getType() instanceof ManagedType<?> next)) {
                return;
            }
            current = child(current, segment);
            type = next;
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
