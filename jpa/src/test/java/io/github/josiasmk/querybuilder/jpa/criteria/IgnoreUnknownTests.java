package io.github.josiasmk.querybuilder.jpa.criteria;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.jpa.Translator;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;

class IgnoreUnknownTests extends IntegrationTestBase {

    private static final QueryDeclaration<Order, ?> STRICT = QueryDeclaration.of(Jpa.model(Order.class))
            .filterables(bind("status"))
            .sortables(
                    bind("order_date"),
                    bind("freight"))
            .includables(bind("customer"))
            .defaultSort("-order_date")
            .build();

    private static final QueryDeclaration<Order, ?> TOLERANT = QueryDeclaration.of(Jpa.model(Order.class))
            .filterables(bind("status"))
            .sortables(
                    bind("order_date"),
                    bind("freight"))
            .includables(bind("customer"))
            .defaultSort("-order_date")
            .ignoreUnknownFilters()
            .ignoreUnknownSorts()
            .ignoreUnknownIncludes()
            .build();

    private List<Integer> ordered(QueryDeclaration<Order, ?> declaration, String... keysAndValues) {
        BaseQuery<Order> query = read(declaration, keysAndValues);
        return orders.findAll(Translator.of(query).filters(), Translator.of(query).sort()).stream().map(Order::getId).toList();
    }

    @Test
    void anUnknownFilterIsRefusedByDefault() {
        assertThatThrownBy(() -> ordered(STRICT, "filter[old_field]", "1"))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void anUnknownFilterChangesNothing() {
        assertThat(ordered(TOLERANT, "filter[status]", "NEW", "filter[old_field]", "1"))
                .isNotEmpty()
                .isEqualTo(ordered(TOLERANT, "filter[status]", "NEW"));
    }

    @Test
    void anUnknownSortGivesTheDefaultOrder() {
        assertThat(ordered(TOLERANT, "sort", "garbage"))
                .hasSizeGreaterThan(1)
                .isEqualTo(ordered(TOLERANT));
    }

    @Test
    void anUnknownSortBesideAKnownOneKeepsTheKnownOne() {
        assertThat(ordered(TOLERANT, "sort", "freight,garbage"))
                .hasSizeGreaterThan(1)
                .isEqualTo(ordered(TOLERANT, "sort", "freight"))
                .isNotEqualTo(ordered(TOLERANT));
    }

    @Test
    void anUnknownRelationChangesNothing() {
        assertThat(ordered(TOLERANT, "include", "customer,garbage"))
                .isNotEmpty()
                .isEqualTo(ordered(TOLERANT, "include", "customer"));
    }
}
