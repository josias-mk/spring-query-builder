package io.github.mkjosias.querybuilder.jpa;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Root;

@FunctionalInterface
public interface JpaIncludeRule<T> {

    void fetch(Root<T> root, CriteriaBuilder builder);
}
