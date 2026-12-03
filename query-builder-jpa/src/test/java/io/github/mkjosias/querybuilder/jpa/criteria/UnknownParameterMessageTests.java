package io.github.mkjosias.querybuilder.jpa.criteria;

import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.custom;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import org.junit.jupiter.api.Test;

class UnknownParameterMessageTests extends IntegrationTestBase {

    private static final JpaUrlQuery<Order> ORDERS = JpaUrlQuery.of(Order.class)
            .sortable(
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
