package io.github.josiasmk.querybuilder.jpa.criteria;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import org.junit.jupiter.api.Test;

class UnknownParameterMessageTests extends IntegrationTestBase {

    private static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Jpa.model(Order.class))
            .sortables(
                    bind("order_date"),
                    custom("freight_rank", (root, cb, ascending) -> ascending
                            ? cb.asc(root.get("freight"))
                            : cb.desc(root.get("freight"))))
            .build();

    @Test
    void anUnknownSortListsTheSortsOfYourOwnToo() {
        assertThatThrownBy(() -> read(ORDERS, "sort", "garbage"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: sort=garbage; allowed: freight_rank, order_date");
    }
}
