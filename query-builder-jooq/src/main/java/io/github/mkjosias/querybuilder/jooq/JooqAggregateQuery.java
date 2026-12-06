package io.github.mkjosias.querybuilder.jooq;

import io.github.mkjosias.querybuilder.computed.Aggregation;
import io.github.mkjosias.querybuilder.computed.Aggregation.Function;
import io.github.mkjosias.querybuilder.path.PathModel;
import io.github.mkjosias.querybuilder.path.ResolvedPath;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;

public final class JooqAggregateQuery implements JooqComputedQuery {

    private final Function function;
    private final String path;
    private final java.util.function.Function<Table<?>, Condition> condition;
    private Aggregation aggregation;
    private ResolvedPath resolved;

    JooqAggregateQuery(Function function, String path, java.util.function.Function<Table<?>, Condition> condition) {
        this.function = function;
        this.path = Objects.requireNonNull(path, "path");
        this.condition = condition;
    }

    public JooqAggregateQuery where(java.util.function.Function<Table<?>, Condition> condition) {
        return new JooqAggregateQuery(function, path, Objects.requireNonNull(condition, "condition"));
    }

    @Override
    public List<String> paths() {
        return List.of(path);
    }

    @Override
    public void bind(PathModel paths) {
        this.resolved = paths.resolve(path);
        this.aggregation = Aggregation.check(function, resolved);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Field<?> compute(Table<?> table, JooqComputedContext context) {
        JooqSql sql = context.sql();
        int relations = aggregation.onColumn() ? resolved.segments().size() - 1 : resolved.segments().size();
        Table<?> from = table;
        List<Table<?>> tables = new ArrayList<>();
        List<Condition> links = new ArrayList<>();
        for (int i = 0; i < relations; i++) {
            JooqSql.Hop hop = sql.hop(from, resolved.segments().get(i));
            tables.add(hop.table());
            links.add(hop.link());
            from = hop.table();
        }
        if (condition != null) {
            links.add(condition.apply(from));
        }
        if (function == Function.EXISTS) {
            return DSL.field(DSL.exists(DSL.selectOne().from(tables).where(links)));
        }
        Field target = aggregation.onColumn() ? from.field(resolved.leaf().name()) : null;
        Field<?> selected =
                switch (function) {
                    case COUNT -> target == null ? DSL.count() : DSL.count(target);
                    case SUM -> DSL.sum(target);
                    case MIN -> DSL.min(target);
                    case MAX -> DSL.max(target);
                    case AVG -> DSL.avg(target);
                    case EXISTS -> throw new IllegalStateException();
                };
        Field<?> value = DSL.field(DSL.select(selected).from(tables).where(links));
        Class<?> result = aggregation.resultType();
        if (function == Function.COUNT) {
            return value.coerce(Long.class);
        }
        return BigDecimal.class.equals(result) || result == null ? value : value.coerce((Class) result);
    }
}
