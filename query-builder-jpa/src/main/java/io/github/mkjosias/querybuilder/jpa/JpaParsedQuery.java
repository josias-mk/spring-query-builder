package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import io.github.mkjosias.querybuilder.sort.CustomSort;
import io.github.mkjosias.querybuilder.value.Computed;
import io.github.mkjosias.querybuilder.value.ComputedRelation;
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
                    if (include.custom() instanceof JpaIncludeRule<?> rule) {
                        ((JpaIncludeRule<T>) rule).fetch(root, cb);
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

    @SuppressWarnings("unchecked")
    public List<jakarta.persistence.criteria.Order> orders(Root<T> root, CriteriaBuilder cb) {
        List<jakarta.persistence.criteria.Order> orders = new ArrayList<>();
        for (CustomSort custom : parsed.customSorts()) {
            orders.add(((JpaSortRule<T>) custom.rule()).order(root, cb, custom.direction() == Sort.Direction.ASC));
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

    public List<Computed> values() {
        return parsed.values();
    }

    public List<ComputedRelation> relationValues() {
        return parsed.relationValues();
    }

    public List<Selection<?>> valueSelections(Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return valueSelections(parsed.values(), root, query, cb);
    }

    public <E> List<Selection<?>> valueSelections(
            ComputedRelation relation, Root<E> child, CriteriaQuery<?> query, CriteriaBuilder cb) {
        return valueSelections(relation.values(), child, query, cb);
    }

    @SuppressWarnings("unchecked")
    private static <E> List<Selection<?>> valueSelections(
            List<Computed> values, Root<E> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        List<Selection<?>> selections = new ArrayList<>();
        for (Computed computed : values) {
            if (!(computed.rule() instanceof JpaValueRule<?> rule)) {
                throw new IllegalStateException("not a JPA value rule: " + computed.name());
            }
            selections.add(((JpaValueRule<E>) rule).value(root, new JpaValueContext(query, cb)).alias(computed.name()));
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
