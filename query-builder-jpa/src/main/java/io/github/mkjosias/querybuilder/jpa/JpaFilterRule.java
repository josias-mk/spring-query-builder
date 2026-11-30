package io.github.mkjosias.querybuilder.jpa;

import org.springframework.data.jpa.domain.Specification;

@FunctionalInterface
public interface JpaFilterRule<T> {

    Specification<T> specification(String raw);
}
