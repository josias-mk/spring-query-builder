package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.computed.Computed;
import io.github.mkjosias.querybuilder.computed.ComputedQuery;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.declaration.CustomComputed;
import io.github.mkjosias.querybuilder.declaration.CustomInclude;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.include.IncludeQuery;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.model.OrderDetail;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ComputedValueTests {

    private static final class Recording implements ComputedQuery {

        private final List<Class<?>> bound = new ArrayList<>();

        @Override
        public void bind(Class<?> type) {
            bound.add(type);
        }
    }

    private static final ComputedQuery PLAIN = new ComputedQuery() {};

    private static CustomComputed<Order> value(String name) {
        return CustomComputed.of(name, PLAIN);
    }

    private static final UrlQuery<Order> ORDERS = UrlQuery.of(Order.class)
            .includable(
                    bind("customer"),
                    bind("details"),
                    value("details_count"),
                    value("quantity_total"))
            .includable("details", value("max_quantity"), value("min_quantity"))
            .build();

    private static ParsedQuery<Order> read(UrlQuery<Order> query, String... keysAndValues) {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            raw.put(keysAndValues[i], Arrays.asList(keysAndValues[i + 1]));
        }
        return query.read(Parameters.of(raw));
    }

    private static ParsedQuery<Order> read(String... keysAndValues) {
        return read(ORDERS, keysAndValues);
    }

    @Test
    void aValueIsAskedLikeAnInclude() {
        ParsedQuery<Order> parsed = read("include", "details_count");

        assertThat(parsed.computed()).extracting(Computed::name).containsExactly("details_count");
        assertThat(parsed.includes()).isEmpty();
    }

    @Test
    void valuesAndRelationsAreSeparatedWhateverTheOrder() {
        ParsedQuery<Order> parsed = read("include", "quantity_total,details,details_count,customer");

        assertThat(parsed.computed()).extracting(Computed::name).containsExactly("quantity_total", "details_count");
        assertThat(parsed.includes()).extracting(include -> include.name()).containsExactly("details", "customer");
    }

    @Test
    void aValueAskedTwiceIsReadOnce() {
        ParsedQuery<Order> parsed = read("include", "details_count,details_count");

        assertThat(parsed.computed()).hasSize(1);
    }

    @Test
    void withoutIncludeThereIsNoValue() {
        ParsedQuery<Order> parsed = read();

        assertThat(parsed.computed()).isEmpty();
        assertThat(parsed.computedRelations()).isEmpty();
    }

    @Test
    void theValuesOfAnIncludedRelationAreRead() {
        ParsedQuery<Order> parsed = read("include", "details,details.max_quantity");

        assertThat(parsed.computedRelations()).hasSize(1);
        ComputedRelation relation = parsed.computedRelations().get(0);
        assertThat(relation.relation()).isEqualTo("details");
        assertThat(relation.path()).isEqualTo("details");
        assertThat(relation.computed()).extracting(Computed::name).containsExactly("max_quantity");
        assertThat(parsed.computed()).isEmpty();
    }

    @Test
    void severalValuesOfARelationKeepTheOrderOfTheUrl() {
        ParsedQuery<Order> parsed = read("include", "details.min_quantity,details,details.max_quantity");

        assertThat(parsed.computedRelations().get(0).computed())
                .extracting(Computed::name)
                .containsExactly("min_quantity", "max_quantity");
    }

    @Test
    void theValuesOfARelationThatIsNotIncludedAreIgnored() {
        ParsedQuery<Order> parsed = read("include", "details.max_quantity");

        assertThat(parsed.computedRelations()).isEmpty();
        assertThat(parsed.includes()).isEmpty();
    }

    @Test
    void aValueOfTheRootAndOneOfARelationCanBeAskedTogether() {
        ParsedQuery<Order> parsed = read("include", "details_count,details,details.max_quantity");

        assertThat(parsed.computed()).hasSize(1);
        assertThat(parsed.computedRelations()).hasSize(1);
    }

    @Test
    void anUnknownValueOfARelationIsRefusedWithTheNamesAllowed() {
        assertThatThrownBy(() -> read("include", "details,details.nope"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: include=details.nope; allowed: customer, details, "
                        + "details.max_quantity, details.min_quantity, details_count, quantity_total");
    }

    @Test
    void anUnknownIncludeListsTheValuesToo() {
        assertThatThrownBy(() -> read("include", "nope"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessageContaining("details_count")
                .hasMessageContaining("details.max_quantity");
    }

    @Test
    void anUnknownValueIsSkippedWhenUnknownIncludesAreIgnored() {
        UrlQuery<Order> lenient = UrlQuery.of(Order.class)
                .includable(bind("details"), value("details_count"))
                .ignoreUnknownIncludes()
                .build();

        ParsedQuery<Order> parsed = read(lenient, "include", "nope,details_count,details");

        assertThat(parsed.computed()).hasSize(1);
        assertThat(parsed.includes()).hasSize(1);
    }

    @Test
    void theQueryOfARootValueIsBoundToTheEntity() {
        Recording rule = new Recording();

        UrlQuery.of(Order.class).includable(CustomComputed.<Order>of("n", rule)).build();

        assertThat(rule.bound).containsExactly(Order.class);
    }

    @Test
    void theQueryOfARelationValueIsBoundToTheRelatedEntity() {
        Recording rule = new Recording();

        UrlQuery.of(Order.class)
                .includable(bind("details"))
                .includable("details", CustomComputed.<Order>of("n", rule))
                .build();

        assertThat(rule.bound).containsExactly(OrderDetail.class);
    }

    @Test
    void aQueryThatRefusesItsEntityStopsTheDeclaration() {
        ComputedQuery refuses = new ComputedQuery() {
            @Override
            public void bind(Class<?> type) {
                throw new IllegalArgumentException("no such path");
            }
        };

        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(CustomComputed.<Order>of("n", refuses))
                        .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("no such path");
    }

    @Test
    void valuesOfARelationThatIsNotDeclaredAreRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable("details", value("max_quantity"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("computations of an undeclared relation: details");
    }

    @Test
    void valuesOfARelationOfYourOwnAreRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(new CustomInclude<Order>("shipped", new IncludeQuery() {}))
                        .includable("shipped", value("n"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("computations of a relation of your own: shipped");
    }

    @Test
    void onlyValuesCanBeDeclaredUnderARelation() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(bind("details"))
                        .includable("details", bind("quantity")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("only computations can be declared under a relation: details");
    }

    @Test
    void aValueDeclaredTwiceUnderTheSameRelationIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(bind("details"))
                        .includable("details", value("n"), value("n"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("computation declared twice: details.n");
    }

    @Test
    void aValueAndARelationCannotShareAName() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).includable(value("details"), bind("details")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("include declared twice: details");
        assertThatThrownBy(() -> UrlQuery.of(Order.class).includable(bind("details"), value("details")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("include declared twice: details");
    }

    @Test
    void twoValuesCannotShareAName() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).includable(value("n"), value("n")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("include declared twice: n");
    }

    @Test
    void aSameNameIsAllowedAtTheRootAndUnderARelation() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .includable(bind("details"), value("n"))
                .includable("details", value("n"))
                .build();

        ParsedQuery<Order> parsed = read(query, "include", "n,details,details.n");

        assertThat(parsed.computed()).hasSize(1);
        assertThat(parsed.computedRelations().get(0).computed()).hasSize(1);
    }

    @Test
    void anIncludeThatEndsOnAnAttributeIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).includable(bind("name", "customer.companyName")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("an include must be a relation: name");
        assertThatThrownBy(() -> UrlQuery.of(Order.class).includable(bind("freight")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("an include must be a relation: freight");
    }
}
