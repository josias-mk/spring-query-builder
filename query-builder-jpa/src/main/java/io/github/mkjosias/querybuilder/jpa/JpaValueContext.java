package io.github.mkjosias.querybuilder.jpa;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;

public record JpaValueContext(CriteriaQuery<?> query, CriteriaBuilder builder) {}
