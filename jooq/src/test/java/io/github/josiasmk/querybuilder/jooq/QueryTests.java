package io.github.josiasmk.querybuilder.jooq;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import org.jooq.Record;
import org.jooq.SelectQuery;
import org.jooq.Table;
import org.junit.jupiter.api.Test;

class QueryTests extends JooqTestBase {

    private static final QueryDeclaration<Record, ?> ORDERS = JooqTestBase.<Record>declare("orders")
            .filterables(bind("status"))
            .sortables(bind("order_date"), bind("freight"))
            .build();

    @Test
    void aDeclarationWrittenWithJooqReadsAJooqQuery() {
        assertThat(ORDERS.read(parameters())).isInstanceOf(Query.class);
    }

    @Test
    void applyOnPutsTheSelectTheWhereAndTheOrderOnASelectQuery() {
        Query<Record> query = (Query<Record>) ORDERS.read(parameters("filter[status]", "NEW", "sort", "-freight"));
        Table<Record> table = Jooq.table(ORDERS);
        SelectQuery<Record> select = DSL_CONTEXT.selectQuery(table);

        query.applyOn(select);

        assertThat(select.fetch().intoMaps())
                .isEqualTo(DSL_CONTEXT
                        .select(query.selects())
                        .from(table)
                        .where(query.filters())
                        .orderBy(query.orders())
                        .fetch()
                        .intoMaps())
                .isNotEmpty();
    }
}
