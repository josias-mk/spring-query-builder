package io.github.josiasmk.querybuilder.jpa;

import java.io.Serializable;

@FunctionalInterface
public interface JpaFilterCondition<T, V> extends JpaFilterQuery<T, V>, Serializable {}
