package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.conversion.Conversion;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;

@SuppressWarnings("serial")
final class HibernateFilterRequest<T> implements Specification<T> {

    private final String name;
    private final String hibernateName;
    private final String raw;
    private final Conversion conversion;
    private boolean applied;

    HibernateFilterRequest(String name, String hibernateName, String raw, Conversion conversion) {
        this.name = name;
        this.hibernateName = hibernateName;
        this.raw = raw;
        this.conversion = conversion;
    }

    String name() {
        return name;
    }

    String hibernateName() {
        return hibernateName;
    }

    String raw() {
        return raw;
    }

    Conversion conversion() {
        return conversion;
    }

    void applied(boolean applied) {
        this.applied = applied;
    }

    @Override
    public Predicate toPredicate(Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        if (!applied) {
            throw new IllegalStateException("filter " + name
                    + " is a Hibernate filter: run the query inside query.withHibernateFilters(entityManager, …)");
        }
        return null;
    }
}
