package io.github.josiasmk.querybuilder.jpa;

import io.github.josiasmk.querybuilder.conversion.Conversion;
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
    private transient Object enabledOn;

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

    Object enabledOn() {
        return enabledOn;
    }

    void enabledOn(Object session) {
        this.enabledOn = session;
    }

    @Override
    public Predicate toPredicate(Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        HibernateFilters.enable(this);
        return null;
    }
}
