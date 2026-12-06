package io.github.mkjosias.querybuilder.jpa.criteria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import org.junit.jupiter.api.Test;

class TextCaseTests extends IntegrationTestBase {

    @Test
    void equalityIgnoresTheCase() {
        assertThat(customerIds("filter[country]", "france")).containsExactlyInAnyOrder("BONAP", "FRUIT");
        assertThat(customerIds("filter[country]", "FRANCE")).containsExactlyInAnyOrder("BONAP", "FRUIT");
    }

    @Test
    void inIgnoresTheCase() {
        assertThat(customerIds("filter[country][in]", "france,GERMANY")).containsExactlyInAnyOrder("ALFKI", "BONAP", "FRUIT");
    }

    @Test
    void notEqualIgnoresTheCase() {
        assertThat(customerIds("filter[country][ne]", "france")).containsExactlyInAnyOrder("ALFKI", "ERNSH", "HANAR");
    }

    @Test
    void exactTakesOneOrSeveralValues() {
        assertThat(customerIds("filter[country][exact]", "France")).containsExactlyInAnyOrder("BONAP", "FRUIT");
        assertThat(customerIds("filter[country][exact]", "France,Germany")).containsExactlyInAnyOrder("ALFKI", "BONAP", "FRUIT");
    }

    @Test
    void exactFollowsTheDatabaseComparison() {
        assumeThat(System.getProperty("db", "postgres")).isEqualTo("postgres");
        assertThat(customerIds("filter[country][exact]", "france")).isEmpty();
    }
}
