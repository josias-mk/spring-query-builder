package io.github.mkjosias.querybuilder.filter;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RepeatedValueTests {

    private static final UrlQueryDeclaration<Order> FREIGHTS = UrlQuery.of(Order.class)
            .filterables(bind("freight"), bind("customer", "customer.id").noSeparator())
            .build();

    @ParameterizedTest
    @ValueSource(strings = {"gt", "gte", "lt", "lte", "null"})
    void aComparisonOfOneValueRefusesARepeatedParameter(String comparison) {
        assertThatThrownBy(() -> FREIGHTS.read(Parameters.of(Map.of("filter[freight][" + comparison + "]", List.of("10", "50")))))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.status()).isEqualTo(422))
                .hasMessage("expected one value");
    }

    @Test
    void aFilterWithoutSeparatorKeepsEveryRepeatedValue() {
        assertThat(FREIGHTS.read(Parameters.of(Map.of("filter[customer]", List.of("A,1", "B,2")))).condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("A,1", "B,2")));
    }

    @Test
    void oneValueStillReads() {
        assertThat(FREIGHTS.read(Parameters.of(Map.of("filter[freight][gt]", List.of("10")))).condition()).isPresent();
    }
}
