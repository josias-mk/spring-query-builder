package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.jpa.criteria.CriteriaTranslator;
import io.github.mkjosias.querybuilder.sort.CustomSort;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.FetchParent;
import jakarta.persistence.criteria.JoinType;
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
                    List<jakarta.persistence.criteria.Order> orders = new ArrayList<>();
                    for (CustomSort custom : parsed.customSorts()) {
                        orders.add(((JpaSortRule<T>) custom.rule())
                                .order(root, cb, custom.direction() == Sort.Direction.ASC));
                    }
                    orders.addAll(QueryUtils.toOrders(parsed.sort(), root, cb));
                    query.orderBy(orders);
                }
            }
            return null;
        };
        return filters.and(fetches);
    }

    public Sort sort() {
        return parsed.customSorts().isEmpty() ? parsed.sort() : Sort.unsorted();
    }

    public List<Include<T>> includes() {
        return parsed.includes();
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
