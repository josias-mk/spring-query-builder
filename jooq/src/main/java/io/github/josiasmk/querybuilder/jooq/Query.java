package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryParts;
import java.util.List;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SelectField;
import org.jooq.SelectQuery;
import org.jooq.SortField;

public final class Query<R extends Record> extends BaseQuery<R> {

    public Query(QueryParts<R> parts) {
        super(parts);
    }

    public Condition filters() {
        return Translator.of(this).filters();
    }

    public List<SortField<?>> orders() {
        return Translator.of(this).orderBy();
    }

    public List<SelectField<?>> selects() {
        return Translator.of(this).columns();
    }

    public List<SelectField<?>> fieldSelections() {
        return Translator.of(this).selections();
    }

    public List<Field<?>> computedSelections() {
        return Translator.of(this).computedSelections();
    }

    public List<Field<?>> includeSelections() {
        return Translator.of(this).includeSelections();
    }

    public <S extends SelectQuery<?>> S applyOn(S select) {
        select.addSelect(selects());
        select.addConditions(filters());
        select.addOrderBy(orders());
        return select;
    }
}
