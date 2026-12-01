package io.github.mkjosias.querybuilder.entry;

import static io.github.mkjosias.querybuilder.condition.Operator.AT_LEAST;
import static io.github.mkjosias.querybuilder.condition.Operator.AT_MOST;
import static io.github.mkjosias.querybuilder.condition.Operator.BETWEEN;
import static io.github.mkjosias.querybuilder.condition.Operator.CONTAINS;
import static io.github.mkjosias.querybuilder.condition.Operator.ENDS_WITH;
import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.condition.Operator.IS;
import static io.github.mkjosias.querybuilder.condition.Operator.IS_NOT;
import static io.github.mkjosias.querybuilder.condition.Operator.LESS_THAN;
import static io.github.mkjosias.querybuilder.condition.Operator.STARTS_WITH;
import static io.github.mkjosias.querybuilder.entry.Entries.property;
import static io.github.mkjosias.querybuilder.entry.Entries.rule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.core.PropertyReferenceException;

class EntriesTests {

    private static ParsedQuery<Order> read(UrlQuery<Order> query, String key, String value) {
        return query.read(Parameters.of(Map.of(key, List.of(value))));
    }

    @Test
    void aFixedComparisonNeedsNoBrackets() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(property("freight_over", "freight").compare(GREATER_THAN))
                .build();

        assertThat(read(query, "filter[freight_over]", "30").condition())
                .contains(new Comparison<Order>("freight", GREATER_THAN, List.of(new BigDecimal("30"))));
        assertThatThrownBy(() -> read(query, "filter[freight_over][gt]", "30"))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void everyFixedComparisonHasItsOperator() {
        Map<Operator, Object> numbers = Map.of(
                IS, new BigDecimal("30"),
                IS_NOT, new BigDecimal("30"),
                GREATER_THAN, new BigDecimal("30"),
                AT_LEAST, new BigDecimal("30"),
                LESS_THAN, new BigDecimal("30"),
                AT_MOST, new BigDecimal("30"));
        numbers.forEach((operator, value) -> {
            UrlQuery<Order> query = UrlQuery.of(Order.class)
                    .filterable(property("fixed", "freight").compare(operator))
                    .build();

            assertThat(read(query, "filter[fixed]", "30").condition())
                    .contains(new Comparison<Order>("freight", operator, List.of(value)));
        });
        for (Operator operator : List.of(CONTAINS, STARTS_WITH, ENDS_WITH)) {
            UrlQuery<Order> query = UrlQuery.of(Order.class)
                    .filterable(property("fixed", "customer.address.city").compare(operator))
                    .build();

            assertThat(read(query, "filter[fixed]", "Ly").condition())
                    .contains(new Comparison<Order>("customer.address.city", operator, List.of("Ly")));
        }
    }

    @Test
    void aComparisonThatNeedsSeveralValuesCannotBeFixed() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).filterable(property("fixed", "freight").compare(BETWEEN)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between");
    }

    @Test
    void compareCannotBeCombinedWithOperatorsOrSeparator() {
        assertThatThrownBy(() -> property("freight").operators(GREATER_THAN).compare(LESS_THAN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("compare cannot be combined");
        assertThatThrownBy(() -> property("freight").compare(GREATER_THAN).separator(";"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("compare cannot be combined");
    }

    @Test
    void optionsChainOnTheSameProperty() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(property("customer", "customer.id").operators(CONTAINS).separator(";"))
                .build();

        assertThat(read(query, "filter[customer]", "ALFKI;BONAP").condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("ALFKI", "BONAP")));
        assertThat(read(query, "filter[customer][contains]", "AL").condition())
                .contains(new Comparison<Order>("customer.id", CONTAINS, List.of("AL")));
        assertThatThrownBy(() -> read(query, "filter[customer][starts]", "AL"))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aPropertyWithoutAPathReadsTheNameInCamelCase() {
        assertThat(property("order_date").resolved()).isEqualTo("orderDate");
        assertThat(property("status").resolved()).isEqualTo("status");
        assertThat(property("details_product", "details.product").resolved()).isEqualTo("details.product");
    }

    @Test
    void aMisspelledDerivedPathIsRefusedWhenDeclared() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).filterable(property("order_dat")))
                .isInstanceOf(PropertyReferenceException.class)
                .hasMessageContaining("orderDat");
    }

    @Test
    void aRuleEntryKeepsItsName() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(rule("shipped", (raw, conversion) -> new Comparison<Order>("shippedDate", Operator.IS_EMPTY, List.of())))
                .build();

        assertThat(read(query, "filter[shipped]", "1").condition())
                .contains(new Comparison<Order>("shippedDate", Operator.IS_EMPTY, List.of()));
    }

    @Test
    void aFilterNameIsDeclaredOnce() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .filterable(property("freight"), property("freight").operators(GREATER_THAN)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("freight");
    }

    @Test
    void aSortAndAnIncludeShareTheirNameWithAFilter() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(property("customer", "customer.id"))
                .sortable(property("customer", "customer.companyName"))
                .includable(property("customer"))
                .build();

        ParsedQuery<Order> read = query.read(Parameters.of(Map.of(
                "filter[customer]", List.of("ALFKI"), "sort", List.of("customer"), "include", List.of("customer"))));

        assertThat(read.condition()).isPresent();
        assertThat(read.sort().toString()).isEqualTo("customer.companyName: ASC");
        assertThat(read.includes()).hasSize(1);
    }
}
