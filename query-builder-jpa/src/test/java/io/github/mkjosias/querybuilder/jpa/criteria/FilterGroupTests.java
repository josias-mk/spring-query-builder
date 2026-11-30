package io.github.mkjosias.querybuilder.jpa.criteria;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import org.junit.jupiter.api.Test;

class FilterGroupTests extends IntegrationTestBase {

    @Test
    void orKeepsEitherSide() {
        assertThat(orderIds("filter[big_or_unshipped]", "1")).containsExactlyInAnyOrder(2, 4, 5, 6, 9, 12);
    }

    @Test
    void anAndWithAnEmbeddedPathKeepsBothSides() {
        assertThat(orderIds("filter[french_and_big]", "1")).containsExactlyInAnyOrder(7, 8, 12);
    }

    @Test
    void anOrGroupInsideAnAndIsParenthesised() {
        assertThat(orderIds("filter[french_extreme]", "1")).containsExactlyInAnyOrder(4, 12);
    }

    @Test
    void anAndInsideAnOrKeepsItsOwnPrecedence() {
        assertThat(orderIds("filter[davolio_or_big_alfki]", "1")).containsExactlyInAnyOrder(2, 4, 7, 10);
    }

    @Test
    void aGroupIsCombinedWithAnotherFilterByAnd() {
        assertThat(orderIds("filter[french_extreme]", "1", "filter[shipper]", "Speedy Express")).containsExactly(12);
    }
}
