package io.github.josiasmk.querybuilder;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.QueryDeclaration.custom;
import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.request.Parameters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UnknownParameterMessageTests {

    private static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Order.class)
            .filterables(
                    bind("order_date"),
                    bind("freight").operators(GREATER_THAN),
                    bind("city", "customer.address.city"),
                    custom("shipped", (raw, conversion) -> new Comparison<Order>("shippedDate", Operator.IS_EMPTY, List.of())))
            .sortables(
                    bind("order_date"),
                    bind("freight"))
            .includables(
                    bind("customer"),
                    bind("details"))
            .build();

    private static void refused(String key, String value, String parameter, String message) {
        Map<String, List<String>> raw = new HashMap<>();
        raw.put(key, List.of(value));
        assertThatThrownBy(() -> ORDERS.read(Parameters.of(raw)))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.parameter()).isEqualTo(parameter);
                    assertThat(e.getMessage()).isEqualTo(message);
                });
    }

    @Test
    void anUnknownFilterListsTheDeclaredFiltersSorted() {
        refused("filter[garbage]", "1", "filter[garbage]",
                "undeclared parameter: filter[garbage]; allowed: city, freight, order_date, shipped");
    }

    @Test
    void anUnknownSortListsTheDeclaredSorts() {
        refused("sort", "garbage", "sort=garbage", "undeclared parameter: sort=garbage; allowed: freight, order_date");
    }

    @Test
    void anUnknownRelationListsTheDeclaredRelations() {
        refused("include", "garbage", "include=garbage", "undeclared parameter: include=garbage; allowed: customer, details");
    }

    @Test
    void aForbiddenComparisonListsTheComparisonsOfThatFilter() {
        refused("filter[freight][contains]", "1", "filter[freight][contains]",
                "undeclared parameter: filter[freight][contains]; allowed: eq, gt");
    }

    @Test
    void aQueryAcceptsNoComparisonInBrackets() {
        refused("filter[shipped][gt]", "1", "filter[shipped][gt]",
                "undeclared parameter: filter[shipped][gt]; allowed: none");
    }
}
