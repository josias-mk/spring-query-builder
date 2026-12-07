package io.github.josiasmk.querybuilder.jpa;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;

public record JpaComputedContext(CriteriaQuery<?> query, CriteriaBuilder builder) {}
