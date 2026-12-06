package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.computed.ComputedQuery;
import org.jooq.Field;
import org.jooq.Table;

@FunctionalInterface
public interface JooqComputedQuery extends ComputedQuery {

    Field<?> compute(Table<?> table, JooqComputedContext context);
}
