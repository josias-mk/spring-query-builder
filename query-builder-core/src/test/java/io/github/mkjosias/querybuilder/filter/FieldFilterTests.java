package io.github.mkjosias.querybuilder.filter;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.UrlQuery.custom;
import static io.github.mkjosias.querybuilder.condition.Operator.CONTAINS;
import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.condition.Or;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.core.PropertyReferenceException;

class FieldFilterTests {

    private static final UrlQuery<Order> ORDERS = UrlQuery.of(Order.class)
            .filterable(
                    bind("order_date"),
                    bind("freight").operators(GREATER_THAN),
                    bind("city", "customer.address.city"),
                    bind("customer", "customer.id"))
            .build();

    private static ParsedQuery<Order> read(String... keysAndValues) {
        Map<String, List<String>> params = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            params.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return ORDERS.read(Parameters.of(params));
    }

    @Test
    void noSeparatorKeepsTheValueWhole() {
        UrlQuery<Order> query = UrlQuery.of(Order.class).filterable(bind("customer", "customer.id").noSeparator()).build();

        ParsedQuery<Order> parsed = query.read(Parameters.of(Map.of("filter[customer]", List.of("ALFKI,BONAP"))));

        assertThat(parsed.condition()).contains(new Comparison<Order>("customer.id", Operator.IS, List.of("ALFKI,BONAP")));
    }

    @Test
    void anEmptySeparatorIsRefusedWhenDeclared() {
        assertThatThrownBy(() -> bind("customer", "customer.id").separator(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a separator cannot be empty: use noSeparator()");
    }

    @Test
    void thePropertyIsDerivedFromTheName() {
        assertThat(read("filter[order_date]", "2026-07-01").condition())
                .contains(new Comparison<Order>("orderDate", Operator.IS, List.of(LocalDate.of(2026, 7, 1))));
    }

    @Test
    void theOperatorIsChosenInTheUrl() {
        assertThat(read("filter[order_date][gte]", "2026-07-01").condition())
                .contains(new Comparison<Order>("orderDate", Operator.AT_LEAST, List.of(LocalDate.of(2026, 7, 1))));
        assertThat(read("filter[order_date][lt]", "2026-07-01").condition())
                .contains(new Comparison<Order>("orderDate", Operator.LESS_THAN, List.of(LocalDate.of(2026, 7, 1))));
        assertThat(read("filter[order_date][ne]", "2026-07-01").condition())
                .contains(new Comparison<Order>("orderDate", Operator.IS_NOT, List.of(LocalDate.of(2026, 7, 1))));
    }

    @Test
    void betweenTakesTwoValues() {
        assertThat(read("filter[order_date][between]", "2026-02-01,2026-03-31").condition())
                .contains(new Comparison<Order>("orderDate", Operator.BETWEEN,
                        List.of(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 3, 31))));
    }

    @Test
    void betweenWithOneValueIsRefusedWith422() {
        assertThatThrownBy(() -> read("filter[order_date][between]", "2026-02-01"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> {
                    assertThat(e.status()).isEqualTo(422);
                    assertThat(e.parameter()).isEqualTo("filter.order_date");
                });
    }

    @Test
    void inIsAlwaysAList() {
        assertThat(read("filter[order_date][in]", "2026-07-01").condition())
                .contains(new Comparison<Order>("orderDate", Operator.IN, List.of(LocalDate.of(2026, 7, 1))));
    }

    @Test
    void nullTrueMeansEmptyAndNullFalseMeansNotEmpty() {
        assertThat(read("filter[order_date][null]", "true").condition())
                .contains(new Comparison<Order>("orderDate", Operator.IS_EMPTY, List.of()));
        assertThat(read("filter[order_date][null]", "false").condition())
                .contains(new Comparison<Order>("orderDate", Operator.IS_NOT_EMPTY, List.of()));
    }

    @Test
    void nullWithAnotherValueIsRefusedWith422() {
        assertThatThrownBy(() -> read("filter[order_date][null]", "maybe"))
                .isInstanceOf(InvalidFilterValueException.class);
    }

    @Test
    void textOperatorsAreOpenOnText() {
        assertThat(read("filter[city][starts]", "Ly").condition())
                .contains(new Comparison<Order>("customer.address.city", Operator.STARTS_WITH, List.of("Ly")));
        assertThat(read("filter[city][contains]", "yo").condition())
                .contains(new Comparison<Order>("customer.address.city", Operator.CONTAINS, List.of("yo")));
    }

    @Test
    void textOperatorsMatchAnyOfTheValues() {
        assertThat(read("filter[city][contains]", "yo,on").condition())
                .contains(new Or<Order>(
                        new Comparison<Order>("customer.address.city", Operator.CONTAINS, List.of("yo")),
                        new Comparison<Order>("customer.address.city", Operator.CONTAINS, List.of("on"))));
    }

    @Test
    void anOperatorOfAnotherTypeIsRefusedWith400() {
        assertThatThrownBy(() -> read("filter[order_date][contains]", "2026"))
                .isInstanceOfSatisfying(UnknownParameterException.class,
                        e -> assertThat(e.parameter()).isEqualTo("filter[order_date][contains]"));
        assertThatThrownBy(() -> read("filter[city][gt]", "A")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void anUnknownOperatorIsRefusedWith400() {
        assertThatThrownBy(() -> read("filter[order_date][near]", "1")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void onlyRestrictsTheOperatorsButKeepsEquality() {
        assertThat(read("filter[freight][gt]", "30").condition())
                .contains(new Comparison<Order>("freight", Operator.GREATER_THAN, List.of(new BigDecimal("30"))));
        assertThat(read("filter[freight]", "30").condition())
                .contains(new Comparison<Order>("freight", Operator.IS, List.of(new BigDecimal("30"))));
        assertThatThrownBy(() -> read("filter[freight][lt]", "5")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void anOperatorOutsideTheTypeIsRefusedWhenDeclared() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).filterable(bind("freight").operators(CONTAINS)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contains");
    }

    @Test
    void aTextPathIsCheckedAgainstTheEntityWhenDeclared() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).filterable(bind("city", "customer.adress.city")))
                .isInstanceOf(PropertyReferenceException.class)
                .hasMessageContaining("address");
    }

    @Test
    void aFilterDeclaredTwiceIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).filterable(bind("freight")).filterable(bind("freight")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anInvalidValueIsRefusedWith422() {
        assertThatThrownBy(() -> read("filter[order_date][gte]", "yesterday"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.parameter()).isEqualTo("filter.order_date"));
    }

    @Test
    void aConversionErrorInsideAQueryIsRefusedWith422() {
        UrlQuery<Order> withRule = UrlQuery.of(Order.class)
                .filterable(custom("ordered_from", (raw, conversion) -> new Comparison<Order>(
                        "orderDate", Operator.AT_LEAST, List.of(conversion.convert(raw, LocalDate.class)))))
                .build();

        assertThatThrownBy(() -> withRule.read(Parameters.of(Map.of("filter[ordered_from]", List.of("yesterday")))))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> {
                    assertThat(e.status()).isEqualTo(422);
                    assertThat(e.parameter()).isEqualTo("filter.ordered_from");
                });
    }

    @Test
    void aQueryAcceptsOnlyTheEqualityForm() {
        UrlQuery<Order> withRule = UrlQuery.of(Order.class)
                .filterable(custom("shipped", (raw, conversion) -> new Comparison<Order>("shippedDate", Operator.IS_EMPTY, List.of())))
                .build();

        assertThatThrownBy(() -> withRule.read(Parameters.of(Map.of("filter[shipped][gt]", List.of("1")))))
                .isInstanceOf(UnknownParameterException.class);
    }
}
