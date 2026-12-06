package io.github.mkjosias.querybuilder.jooq;

import java.io.Serializable;

@FunctionalInterface
public interface JooqFilterCondition<V> extends JooqFilterQuery<V>, Serializable {}
