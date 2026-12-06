package io.github.mkjosias.querybuilder.filter;

import static io.github.mkjosias.querybuilder.utils.OrderQueries.read;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.condition.And;
import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.condition.Or;
import io.github.mkjosias.querybuilder.model.Order;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class FilterTests {

    @Test
    void exactWithOneValueIsEquality() {
        assertThat(read("filter[customer]", "ALFKI").condition())
                .contains(new Comparison<Order>("customer.id", Operator.IS, List.of("ALFKI")));
    }

    @Test
    void exactWithSeveralValuesIsIn() {
        assertThat(read("filter[customer]", "ALFKI,HANAR").condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("ALFKI", "HANAR")));
    }

    @Test
    void noFilterGivesNoCondition() {
        assertThat(read().condition()).isEmpty();
    }

    @Test
    void severalFiltersAreCombinedWithAnd() {
        Condition<Order> condition = read("filter[customer]", "ALFKI", "filter[country]", "Germany").condition().orElseThrow();

        assertThat(condition).isInstanceOf(And.class);
        And<Order> and = (And<Order>) condition;
        assertThat(List.of(and.left(), and.right())).containsExactlyInAnyOrder(
                new Comparison<Order>("customer.id", Operator.IS, List.of("ALFKI")),
                new Comparison<Order>("customer.address.country", Operator.IS, List.of("Germany")));
    }

    @Test
    void scopeReceivesTheConvertedValue() {
        assertThat(read("filter[ordered_from]", "2026-07-01").condition())
                .contains(new Comparison<Order>("orderDate", Operator.AT_LEAST, List.of(LocalDate.of(2026, 7, 1))));
    }

    @Test
    void callbackReceivesTheRawText() {
        Condition<Order> condition = read("filter[place]", "France:Lyon").condition().orElseThrow();

        assertThat(condition).isEqualTo(new And<>(
                new Comparison<Order>("customer.address.country", Operator.IS, List.of("France")),
                new Comparison<Order>("customer.address.city", Operator.IS, List.of("Lyon"))));
    }

    @Test
    void startsWithAndEndsWithUseTheirOwnOperator() {
        assertThat(read("filter[company_start]", "ha").condition())
                .contains(new Comparison<Order>("customer.companyName", Operator.STARTS_WITH, List.of("ha")));
        assertThat(read("filter[company_end]", "del").condition())
                .contains(new Comparison<Order>("customer.companyName", Operator.ENDS_WITH, List.of("del")));
    }

    @Test
    void compareConvertsTheValueToThePropertyType() {
        assertThat(read("filter[freight_over]", "100.50").condition())
                .contains(new Comparison<Order>("freight", Operator.GREATER_THAN, List.of(new BigDecimal("100.50"))));
        assertThat(read("filter[freight_not]", "7").condition())
                .contains(new Comparison<Order>("freight", Operator.IS_NOT, List.of(new BigDecimal("7"))));
    }

    @Test
    void filterOnARelatedPropertyUsesTheDottedPath() {
        assertThat(read("filter[country]", "France").condition())
                .contains(new Comparison<Order>("customer.address.country", Operator.IS, List.of("France")));
    }

    @Test
    void anyMatchAppliesTheValueToEveryMemberWithOr() {
        Condition<Order> condition = read("filter[search]", "x").condition().orElseThrow();

        assertThat(condition).isEqualTo(new Or<>(
                new Comparison<Order>("customer.companyName", Operator.CONTAINS, List.of("x")),
                new Comparison<Order>("employee.lastName", Operator.CONTAINS, List.of("x"))));
    }

    @Test
    void allMatchAppliesTheValueToEveryMemberWithAnd() {
        Condition<Order> condition = read("filter[both]", "x").condition().orElseThrow();

        assertThat(condition).isEqualTo(new And<>(
                new Comparison<Order>("customer.id", Operator.IS, List.of("x")),
                new Comparison<Order>("customer.address.country", Operator.IS, List.of("x"))));
    }
}
