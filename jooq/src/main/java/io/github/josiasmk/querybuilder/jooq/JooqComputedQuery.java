package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.computed.ComputedQuery;
import org.jooq.Field;
import org.jooq.Table;

@FunctionalInterface
public interface JooqComputedQuery extends ComputedQuery {

    Field<?> compute(Table<?> table, JooqComputedContext context);
}
