package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.sort.SortQuery;
import org.jooq.SortField;
import org.jooq.Table;

@FunctionalInterface
public interface JooqSortQuery extends SortQuery {

    SortField<?> order(Table<?> table, boolean ascending);
}
