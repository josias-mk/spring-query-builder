package io.github.josiasmk.querybuilder.jpa.criteria;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import org.junit.jupiter.api.Test;

class FilterTests extends IntegrationTestBase {

    @Test
    void noFilterReturnsEveryOrder() {
        assertThat(orderIds()).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12);
    }

    @Test
    void exactOnATextKeyIsEquality() {
        assertThat(orderIds("filter[customer]", "ALFKI")).containsExactlyInAnyOrder(1, 2, 11);
    }

    @Test
    void exactWithSeveralValuesIsIn() {
        assertThat(orderIds("filter[customer]", "ALFKI,HANAR")).containsExactlyInAnyOrder(1, 2, 10, 11);
    }

    @Test
    void isNotKeepsEveryOtherValue() {
        assertThat(orderIds("filter[customer_not]", "ALFKI")).containsExactlyInAnyOrder(3, 4, 5, 6, 7, 8, 9, 10, 12);
    }

    @Test
    void greaterThanAndLessThanExcludeTheBound() {
        assertThat(orderIds("filter[freight_over]", "61.02")).containsExactlyInAnyOrder(5, 12);
        assertThat(orderIds("filter[freight_under]", "9")).containsExactlyInAnyOrder(4, 11);
    }

    @Test
    void atLeastAndAtMostIncludeTheBound() {
        assertThat(orderIds("filter[freight_min]", "70")).containsExactlyInAnyOrder(5, 12);
        assertThat(orderIds("filter[freight_max]", "12.50")).containsExactlyInAnyOrder(3, 4, 11);
    }

    @Test
    void betweenIncludesBothBounds() {
        assertThat(orderIds("filter[freight_range]", "20..45.30")).containsExactlyInAnyOrder(1, 7, 8, 10);
    }

    @Test
    void anOrderWithoutFreightNeverMatchesAComparison() {
        assertThat(orderIds("filter[freight_over]", "0")).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12);
    }

    @Test
    void dateBoundsAreInclusive() {
        assertThat(orderIds("filter[ordered_from]", "2026-05-02")).containsExactlyInAnyOrder(8, 9, 10, 11, 12);
        assertThat(orderIds("filter[ordered_to]", "2026-02-20")).containsExactlyInAnyOrder(1, 2, 3);
        assertThat(orderIds("filter[ordered_from]", "2026-03-01", "filter[ordered_to]", "2026-04-01"))
                .containsExactlyInAnyOrder(4, 5, 6);
    }

    @Test
    void isEmptyOnASingleValueOrARelationKeepsTheRowsWithoutIt() {
        assertThat(orderIds("filter[not_shipped]", "1")).containsExactlyInAnyOrder(4, 6, 9, 12);
        assertThat(orderIds("filter[no_shipper]", "1")).containsExactlyInAnyOrder(6);
        assertThat(orderIds("filter[no_employee]", "1")).containsExactlyInAnyOrder(6);
    }

    @Test
    void severalFiltersAreCombinedWithAnd() {
        assertThat(orderIds("filter[customer]", "FRUIT", "filter[not_shipped]", "1")).containsExactlyInAnyOrder(9);
    }
}
