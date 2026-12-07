package io.github.josiasmk.querybuilder.filter;

import static io.github.josiasmk.querybuilder.utils.OrderQueries.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.model.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NullFlagTests {

    @ParameterizedTest
    @ValueSource(strings = {"true", "TRUE", "1", "yes", "On"})
    void aTrueFlagMeansEmpty(String flag) {
        assertThat(read("filter[country][null]", flag).condition())
                .contains(new Comparison<Order>("customer.address.country", Operator.IS_EMPTY, java.util.List.of()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"false", "FALSE", "0", "no", "OFF"})
    void aFalseFlagMeansNotEmpty(String flag) {
        assertThat(read("filter[country][null]", flag).condition())
                .contains(new Comparison<Order>("customer.address.country", Operator.IS_NOT_EMPTY, java.util.List.of()));
    }

    @Test
    void anythingElseIsRefused() {
        assertThatThrownBy(() -> read("filter[country][null]", "maybe"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.status()).isEqualTo(422));
    }
}
