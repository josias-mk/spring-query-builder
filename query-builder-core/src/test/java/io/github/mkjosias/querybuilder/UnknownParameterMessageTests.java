package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.entry.Entries.property;
import static io.github.mkjosias.querybuilder.entry.Entries.rule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UnknownParameterMessageTests {

    private static final UrlQuery<Order> ORDERS = UrlQuery.of(Order.class)
            .filterable(
                    property("order_date"),
                    property("freight").operators(GREATER_THAN),
                    property("city", "customer.address.city"),
                    rule("shipped", (raw, conversion) -> new Comparison<Order>("shippedDate", Operator.IS_EMPTY, List.of())))
            .sortable(
                    property("order_date"),
                    property("freight"))
            .includable(
                    property("customer"),
                    property("details"))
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
    void aRuleAcceptsNoComparisonInBrackets() {
        refused("filter[shipped][gt]", "1", "filter[shipped][gt]",
                "undeclared parameter: filter[shipped][gt]; allowed: none");
    }
}
