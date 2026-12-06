package io.github.mkjosias.querybuilder.filter;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.condition.Or;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class EmptyPartTests {

    private static final UrlQueryDeclaration<Order> BY_COUNTRY = UrlQuery.of(Order.class)
            .filterables(bind("country", "customer.address.country"))
            .build();

    private static Comparison<Order> country(Operator operator, String value) {
        return new Comparison<>("customer.address.country", operator, List.of(value));
    }

    private static Object condition(String key, String value) {
        return BY_COUNTRY.read(Parameters.of(Map.of(key, List.of(value)))).condition().orElse(null);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "filter[country][contains] | ,France", "filter[country][contains] | France,",
        "filter[country] | ,,France", "filter[country] | France,,"
    })
    void anEmptyPartBetweenSeparatorsIsNotAValue(String key, String value) {
        Operator operator = key.endsWith("[contains]") ? Operator.CONTAINS : Operator.IS;

        assertThat(condition(key, value)).isEqualTo(country(operator, "France"));
    }

    @Test
    void anEmptyPartInTheMiddleDoesNotMatchEverything() {
        assertThat(condition("filter[country][contains]", "France,,Spain"))
                .isEqualTo(new Or<>(country(Operator.CONTAINS, "France"), country(Operator.CONTAINS, "Spain")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "filter[country]", "filter[country][in]", "filter[country][contains]", "filter[country][starts]",
        "filter[country][ends]"
    })
    void aValueMadeOfSeparatorsOnlyIsRefused(String key) {
        assertThatThrownBy(() -> condition(key, ",,"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.status()).isEqualTo(422))
                .hasMessage("no value between the separators");
    }
}
