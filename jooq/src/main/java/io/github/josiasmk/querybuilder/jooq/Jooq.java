package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.declaration.CustomSort;
import io.github.josiasmk.querybuilder.declaration.Sortable;
import java.util.List;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SelectField;
import org.jooq.SortField;
import org.jooq.Table;

public final class Jooq {

    public static final JooqComputations includable = new JooqComputations();

    private Jooq() {}

    public static <R extends Record> JooqPathModel<R> model(Table<R> table) {
        if (table.getSchema() == null) {
            throw new IllegalArgumentException("table " + table.getName() + " has no schema: give its tables with model(table, tables)");
        }
        return model(table, table.getSchema().getTables());
    }

    public static <R extends Record> JooqPathModel<R> model(Table<R> table, List<? extends Table<?>> tables) {
        return new JooqPathModel<>(table, tables);
    }

    @SuppressWarnings("overloads")
    public static <E, V> JooqCustomFilter<E, V> custom(String name, JooqFilterQuery<V> query) {
        return new JooqCustomFilter<>(name, query, null, List.of());
    }

    @SuppressWarnings("overloads")
    public static <E, V> JooqCustomFilter<E, V> custom(String name, JooqFilterCondition<V> condition) {
        return new JooqCustomFilter<>(name, condition, null, List.of());
    }

    @SuppressWarnings("overloads")
    public static <E> Sortable<E, JooqPathModel<?>> custom(String name, JooqSortQuery query) {
        return new CustomSort<>(name, query);
    }

    @SuppressWarnings("unchecked")
    public static <R extends Record> Table<R> table(QueryDeclaration<R, ?> declaration) {
        return ((JooqPathModel<R>) declaration.paths()).table();
    }
}
