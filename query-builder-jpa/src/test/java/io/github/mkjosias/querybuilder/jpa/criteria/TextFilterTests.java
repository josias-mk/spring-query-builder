package io.github.mkjosias.querybuilder.jpa.criteria;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import org.junit.jupiter.api.Test;

class TextFilterTests extends IntegrationTestBase {

    @Test
    void partialMatchesAnywhereIgnoringCase() {
        assertThat(customerIds("filter[company]", "ha")).containsExactlyInAnyOrder("ERNSH", "HANAR");
        assertThat(customerIds("filter[company]", "FRUIT")).containsExactly("FRUIT");
        assertThat(customerIds("filter[company]", "fruit")).containsExactly("FRUIT");
    }

    @Test
    void startsWithMatchesOnlyThePrefix() {
        assertThat(customerIds("filter[company_start]", "ha")).containsExactly("HANAR");
    }

    @Test
    void endsWithMatchesOnlyTheSuffix() {
        assertThat(customerIds("filter[company_end]", "HANDEL")).containsExactly("ERNSH");
    }

    @Test
    void anApostropheIsPartOfTheValue() {
        assertThat(customerIds("filter[company]", "app'")).containsExactly("BONAP");
        assertThat(customerIds("filter[company_end]", "app'")).containsExactly("BONAP");
    }

    @Test
    void aPercentSignIsALiteralNotAWildcard() {
        assertThat(customerIds("filter[company]", "%")).containsExactly("FRUIT");
        assertThat(customerIds("filter[company]", "100%")).containsExactly("FRUIT");
    }

    @Test
    void anUnderscoreIsALiteralNotAWildcard() {
        assertThat(customerIds("filter[company]", "_")).containsExactly("FRUIT");
        assertThat(customerIds("filter[company]", "t_m")).containsExactly("FRUIT");
    }

    @Test
    void aMissingValueNeverMatches() {
        assertThat(customerIds("filter[contact]", "a")).containsExactlyInAnyOrder("ALFKI", "BONAP", "FRUIT", "HANAR");
    }

    @Test
    void anyMatchAppliesTheValueToEveryMemberWithOr() {
        assertThat(customerIds("filter[search]", "mar")).containsExactlyInAnyOrder("ALFKI", "FRUIT", "HANAR");
    }

    @Test
    void allMatchAppliesTheValueToEveryMemberWithAnd() {
        assertThat(customerIds("filter[search_all]", "a")).containsExactlyInAnyOrder("ALFKI", "BONAP", "FRUIT", "HANAR");
    }

    @Test
    void aFilterOnAnEmbeddedValueNeedsNoJoin() {
        assertThat(customerIds("filter[city]", "Lyon")).containsExactly("FRUIT");
        assertThat(customerIds("filter[country]", "France")).containsExactlyInAnyOrder("BONAP", "FRUIT");
    }
}
