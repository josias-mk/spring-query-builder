package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryParts;
import io.github.josiasmk.querybuilder.computed.ComputedRelation;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class Query<T> extends BaseQuery<T> {

    public Query(QueryParts<T> parts) {
        super(parts);
    }

    public Specification<T> specification() {
        return Translator.of(this).specification();
    }

    public List<jakarta.persistence.criteria.Order> orders(Root<T> root, CriteriaBuilder cb) {
        return Translator.of(this).orders(root, cb);
    }

    public List<Selection<?>> selects(Root<T> root) {
        return Translator.of(this).selections(root);
    }

    public List<Selection<?>> computedSelections(Root<T> root, CriteriaQuery<?> criteria, CriteriaBuilder cb) {
        return Translator.of(this).computedSelections(root, criteria, cb);
    }

    public <E> List<Selection<?>> computedSelections(
            ComputedRelation relation, Root<E> child, CriteriaQuery<?> criteria, CriteriaBuilder cb) {
        return Translator.of(this).computedSelections(relation, child, criteria, cb);
    }

    public <C extends CriteriaQuery<?>> C applyOn(C criteria, Root<T> root, CriteriaBuilder cb) {
        Predicate where = specification().toPredicate(root, criteria, cb);
        if (where != null) {
            criteria.where(where);
        }
        criteria.orderBy(orders(root, cb));
        if (!fields().isEmpty()) {
            criteria.multiselect(selects(root));
        }
        return criteria;
    }
}
