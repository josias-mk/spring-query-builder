package io.github.mkjosias.querybuilder.jpa.criteria;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.custom;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import org.junit.jupiter.api.Test;

class UnknownParameterMessageTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Order> ORDERS = UrlQuery.of(Jpa.model(Order.class))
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
