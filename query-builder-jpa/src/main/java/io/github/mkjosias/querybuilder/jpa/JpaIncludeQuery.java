package io.github.mkjosias.querybuilder.jpa;

import io.github.mkjosias.querybuilder.include.IncludeQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaIncludeQuery<T> extends IncludeQuery {

    void fetch(Root<T> root, CriteriaBuilder builder);
}
