package io.github.mkjosias.querybuilder.request;

import static io.github.mkjosias.querybuilder.utils.OrderQueries.read;
import static io.github.mkjosias.querybuilder.utils.OrderQueries.readAll;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.model.Order;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ParametersTests {

    @Test
    void aRepeatedParameterGivesSeveralValues() {
        assertThat(readAll(Map.of("filter[customer]", List.of("ALFKI", "HANAR"))).condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("ALFKI", "HANAR")));
    }

    @Test
    void theArrayNotationGivesSeveralValues() {
        assertThat(readAll(Map.of("filter[customer][]", List.of("ALFKI", "HANAR"))).condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("ALFKI", "HANAR")));
    }

    @Test
    void theArrayNotationOfOneValueIsEquality() {
        assertThat(readAll(Map.of("filter[customer][]", List.of("ALFKI"))).condition())
                .contains(new Comparison<Order>("customer.id", Operator.IS, List.of("ALFKI")));
    }

    @Test
    void anEmptyValueIsIgnored() {
        assertThat(read("filter[customer]", "").condition()).isEmpty();
        assertThat(readAll(Map.of("filter[customer]", List.of(""))).condition()).isEmpty();
    }

    @Test
    void anEmptyValueNextToAValueIsIgnored() {
        assertThat(readAll(Map.of("filter[customer]", List.of("", "ALFKI"))).condition())
                .contains(new Comparison<Order>("customer.id", Operator.IS, List.of("ALFKI")));
    }

    @Test
    void aFilterCanHaveItsOwnDelimiter() {
        assertThat(read("filter[customer_semicolon]", "ALFKI;HANAR").condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("ALFKI", "HANAR")));
    }

    @Test
    void aCommaIsPartOfTheValueWhenTheDelimiterIsAnother() {
        assertThat(read("filter[customer_semicolon]", "ALFKI,HANAR").condition())
                .contains(new Comparison<Order>("customer.id", Operator.IS, List.of("ALFKI,HANAR")));
    }

    @Test
    void repeatedValuesAreJoinedWithTheDelimiterOfTheFilter() {
        assertThat(readAll(Map.of("filter[customer_semicolon]", List.of("A,1", "B,2"))).condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("A,1", "B,2")));
    }

    @Test
    void aFilterThatDoesNotSplitRefusesARepeatedValue() {
        assertThatThrownBy(() -> readAll(Map.of("filter[company]", List.of("first", "last"))))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.status()).isEqualTo(422));
    }
}
