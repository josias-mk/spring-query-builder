package io.github.josiasmk.querybuilder.jooq;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jooq.Jooq.includable;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.jooq.Record;
import org.jooq.Result;
import org.junit.jupiter.api.Test;

class FirstJooqTests extends JooqTestBase {

    private static final QueryDeclaration<Record, ?> ORDERS = JooqTestBase.<Record>declare("orders")
            .filterables(
                    bind("status"),
                    bind("country", "customer.country"),
                    bind("product", "order_details.product.name"),
                    bind("category", "order_details.product.category.name"),
                    bind("quantity", "order_details.quantity"))
            .sortables(bind("order_date"), bind("company", "customer.company_name"))
            .includables(
                    bind("details", "order_details"),
                    bind("customer"),
                    includable.count("details_count", "order_details"))
            .build();

    @Test
    void filtersThroughRelationsGiveTheSameOrdersAsJpa() {
        assertThat(ids(ORDERS, "filter[status]", "NEW")).containsExactly(4, 9, 12);
        assertThat(ids(ORDERS, "filter[country]", "France")).containsExactlyInAnyOrder(3, 4, 7, 8, 9, 12);
        assertThat(ids(ORDERS, "filter[product][some]", "Chai")).containsExactly(1, 4, 7, 11);
        assertThat(ids(ORDERS, "filter[category][some]", "Seafood")).containsExactly(1, 2, 5, 8, 9, 12);
        assertThat(ids(ORDERS, "filter[product][none]", "Chai")).containsExactly(2, 3, 5, 6, 8, 9, 10, 12);
        assertThat(ids(ORDERS, "filter[quantity][every][gt]", "5")).containsExactly(7, 10);
        assertThat(ids(ORDERS, "filter[product][none][contains]", "Cha")).containsExactly(3, 5, 8, 10, 12);
        assertThat(ids(ORDERS, "filter[product][some]", "Chai", "filter[category][some]", "Seafood")).isEmpty();
    }

    @Test
    void sortsGoThroughARelationAndEndOnThePrimaryKey() {
        assertThat(ids(ORDERS, "sort", "-company,-order_date")).containsExactly(10, 6, 5, 12, 4, 3, 11, 2, 1, 9, 8, 7);
        assertThat(ids(ORDERS, "sort", "-company")).containsExactly(10, 5, 6, 3, 4, 12, 1, 2, 11, 7, 8, 9);
    }

    @Test
    void includesAndComputationsAreSelected() {
        BaseQuery<Record> query = ORDERS.read(parameters("include", "details,details_count", "filter[status]", "NEW"));
        Result<Record> rows = DSL_CONTEXT.select(Jooq.table(ORDERS).fields())
                .select(Translator.of(query).includeSelections())
                .select(Translator.of(query).computedSelections())
                .from(Jooq.table(ORDERS))
                .where(Translator.of(query).filters())
                .orderBy(Translator.of(query).orderBy())
                .fetch();

        assertThat(rows).hasSize(3);
        List<Integer> lines = rows.stream().map(row -> ((Result<?>) row.get("order_details")).size()).toList();
        List<Long> counts = rows.stream().map(row -> row.get("details_count", Long.class)).toList();
        assertThat(lines).isEqualTo(counts.stream().map(Long::intValue).toList());
    }
}
