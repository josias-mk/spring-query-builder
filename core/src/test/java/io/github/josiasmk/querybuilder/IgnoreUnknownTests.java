package io.github.josiasmk.querybuilder;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.include.Include;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.request.Parameters;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class IgnoreUnknownTests {

    private static QueryDeclaration.Builder<Order, ?, Object> declaration() {
        return QueryDeclaration.of(Order.class)
                .filterables(bind("order_date"))
                .sortables(
                        bind("order_date"),
                        bind("freight"))
                .includables(bind("customer"))
                .defaultSort("-order_date");
    }

    private static Parameters parameters(String... keysAndValues) {
        Map<String, List<String>> raw = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            raw.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return Parameters.of(raw);
    }

    @Test
    void anUnknownFilterIsRefusedByDefault() {
        QueryDeclaration<Order, ?> query = declaration().build();

        assertThatThrownBy(() -> query.read(parameters("filter[old_field]", "1")))
                .isInstanceOfSatisfying(UnknownParameterException.class,
                        e -> assertThat(e.parameter()).isEqualTo("filter[old_field]"));
    }

    @Test
    void anUnknownFilterIsSkippedAndTheKnownOnesStillApply() {
        QueryDeclaration<Order, ?> query = declaration().ignoreUnknownFilters().build();

        assertThat(query.read(parameters("filter[old_field]", "1")).condition()).isEmpty();
        assertThat(query.read(parameters("filter[old_field]", "1", "filter[order_date]", "2026-07-01")).condition())
                .contains(new Comparison<Order>("orderDate", Operator.IS, List.of(LocalDate.of(2026, 7, 1))));
    }

    @Test
    void anUnknownRelationIsSkippedAndTheKnownOnesStillLoad() {
        QueryDeclaration<Order, ?> query = declaration().ignoreUnknownIncludes().build();

        assertThat(query.read(parameters("include", "customer,garbage")).includes())
                .extracting(Include::name)
                .containsExactly("customer");
    }

    @Test
    void anUnknownSortIsSkippedAndTheKnownOnesStillApply() {
        QueryDeclaration<Order, ?> query = declaration().ignoreUnknownSorts().build();

        assertThat(query.read(parameters("sort", "freight,garbage")).sort())
                .isEqualTo(Sort.by(Sort.Order.asc("freight").nullsLast()));
    }

    @Test
    void whenNoValidSortRemainsTheDefaultSortApplies() {
        QueryDeclaration<Order, ?> query = declaration().ignoreUnknownSorts().build();

        assertThat(query.read(parameters("sort", "garbage")).sort())
                .isEqualTo(Sort.by(Sort.Order.desc("orderDate").nullsLast()));
    }

    @Test
    void eachOptionIgnoresOnlyItsOwnKind() {
        QueryDeclaration<Order, ?> query = declaration().ignoreUnknownFilters().build();

        assertThatThrownBy(() -> query.read(parameters("sort", "garbage")))
                .isInstanceOf(UnknownParameterException.class);
        assertThatThrownBy(() -> query.read(parameters("include", "garbage")))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aDeclaredFilterIsStillChecked() {
        QueryDeclaration<Order, ?> query = declaration().ignoreUnknownFilters().build();

        assertThatThrownBy(() -> query.read(parameters("filter[order_date]", "not-a-date")))
                .isInstanceOf(InvalidFilterValueException.class);
        assertThatThrownBy(() -> query.read(parameters("filter[order_date][contains]", "2026")))
                .isInstanceOf(UnknownParameterException.class);
    }
}
