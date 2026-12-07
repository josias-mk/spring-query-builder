package io.github.josiasmk.querybuilder.jooq;

import io.github.josiasmk.querybuilder.declaration.CustomComputed;
import java.util.Objects;
import java.util.function.Function;
import org.jooq.Condition;
import org.jooq.Table;

public record JooqAggregate<E>(String name, JooqAggregateQuery query) implements CustomComputed<E, JooqPathModel<?>> {

    public JooqAggregate {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(query, "query");
    }

    public JooqAggregate<E> where(Function<Table<?>, Condition> condition) {
        return new JooqAggregate<>(name, query.where(condition));
    }
}
