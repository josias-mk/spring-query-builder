package io.github.josiasmk.querybuilder.jooq;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import org.jooq.Record;
import org.junit.jupiter.api.Test;

class TextCaseTests extends JooqTestBase {

    private static final QueryDeclaration<Record, ?> CUSTOMERS = JooqTestBase.<Record>declare("customers")
            .filterables(bind("country"))
            .build();

    @Test
    void equalityIgnoresTheCase() {
        assertThat(ids(CUSTOMERS, "filter[country]", "france")).containsExactlyInAnyOrder("BONAP", "FRUIT");
        assertThat(ids(CUSTOMERS, "filter[country]", "FRANCE")).containsExactlyInAnyOrder("BONAP", "FRUIT");
    }

    @Test
    void inIgnoresTheCase() {
        assertThat(ids(CUSTOMERS, "filter[country][in]", "france,GERMANY")).containsExactlyInAnyOrder("ALFKI", "BONAP", "FRUIT");
    }

    @Test
    void notEqualIgnoresTheCase() {
        assertThat(ids(CUSTOMERS, "filter[country][ne]", "france")).containsExactlyInAnyOrder("ALFKI", "ERNSH", "HANAR");
    }

    @Test
    void exactTakesOneOrSeveralValues() {
        assertThat(ids(CUSTOMERS, "filter[country][exact]", "France")).containsExactlyInAnyOrder("BONAP", "FRUIT");
        assertThat(ids(CUSTOMERS, "filter[country][exact]", "France,Germany")).containsExactlyInAnyOrder("ALFKI", "BONAP", "FRUIT");
    }

    @Test
    void exactFollowsTheDatabaseComparison() {
        assumeThat(System.getProperty("db", "postgres")).isEqualTo("postgres");
        assertThat(ids(CUSTOMERS, "filter[country][exact]", "france")).isEmpty();
    }
}
