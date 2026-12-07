package io.github.josiasmk.querybuilder;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.computed.Computed;
import io.github.josiasmk.querybuilder.computed.ComputedQuery;
import io.github.josiasmk.querybuilder.computed.ComputedRelation;
import io.github.josiasmk.querybuilder.declaration.CustomComputed;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.model.OrderDetail;
import io.github.josiasmk.querybuilder.request.Parameters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import io.github.josiasmk.querybuilder.path.PathModel;
import org.junit.jupiter.api.Test;

class ComputedValueTests {

    private static final class Recording implements ComputedQuery {

        private final List<Class<?>> bound = new ArrayList<>();

        @Override
        public void bind(PathModel paths) {
            bound.add(paths.type());
        }
    }

    private static final ComputedQuery PLAIN = new ComputedQuery() {};

    private static CustomComputed<Order, Object> value(String name) {
        return CustomComputed.of(name, PLAIN);
    }

    private static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Order.class)
            .includables(
                    bind("customer"),
                    bind("details"),
                    value("details_count"),
                    value("quantity_total"))
            .includables("details", value("max_quantity"), value("min_quantity"))
            .build();

    private static BaseQuery<Order> read(QueryDeclaration<Order, ?> query, String... keysAndValues) {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            raw.put(keysAndValues[i], Arrays.asList(keysAndValues[i + 1]));
        }
        return query.read(Parameters.of(raw));
    }

    private static BaseQuery<Order> read(String... keysAndValues) {
        return read(ORDERS, keysAndValues);
    }

    @Test
    void aValueIsAskedLikeAnInclude() {
        BaseQuery<Order> parsed = read("include", "details_count");

        assertThat(parsed.computed()).extracting(Computed::name).containsExactly("details_count");
        assertThat(parsed.includes()).isEmpty();
    }

    @Test
    void valuesAndRelationsAreSeparatedWhateverTheOrder() {
        BaseQuery<Order> parsed = read("include", "quantity_total,details,details_count,customer");

        assertThat(parsed.computed()).extracting(Computed::name).containsExactly("quantity_total", "details_count");
        assertThat(parsed.includes()).extracting(include -> include.name()).containsExactly("details", "customer");
    }

    @Test
    void aValueAskedTwiceIsReadOnce() {
        BaseQuery<Order> parsed = read("include", "details_count,details_count");

        assertThat(parsed.computed()).hasSize(1);
    }

    @Test
    void withoutIncludeThereIsNoValue() {
        BaseQuery<Order> parsed = read();

        assertThat(parsed.computed()).isEmpty();
        assertThat(parsed.computedRelations()).isEmpty();
    }

    @Test
    void theValuesOfAnIncludedRelationAreRead() {
        BaseQuery<Order> parsed = read("include", "details,details.max_quantity");

        assertThat(parsed.computedRelations()).hasSize(1);
        ComputedRelation relation = parsed.computedRelations().get(0);
        assertThat(relation.relation()).isEqualTo("details");
        assertThat(relation.path()).isEqualTo("details");
        assertThat(relation.computed()).extracting(Computed::name).containsExactly("max_quantity");
        assertThat(parsed.computed()).isEmpty();
    }

    @Test
    void severalValuesOfARelationKeepTheOrderOfTheUrl() {
        BaseQuery<Order> parsed = read("include", "details.min_quantity,details,details.max_quantity");

        assertThat(parsed.computedRelations().get(0).computed())
                .extracting(Computed::name)
                .containsExactly("min_quantity", "max_quantity");
    }

    @Test
    void theValuesOfARelationThatIsNotIncludedAreIgnored() {
        BaseQuery<Order> parsed = read("include", "details.max_quantity");

        assertThat(parsed.computedRelations()).isEmpty();
        assertThat(parsed.includes()).isEmpty();
    }

    @Test
    void aValueOfTheRootAndOneOfARelationCanBeAskedTogether() {
        BaseQuery<Order> parsed = read("include", "details_count,details,details.max_quantity");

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
        QueryDeclaration<Order, ?> lenient = QueryDeclaration.of(Order.class)
                .includables(bind("details"), value("details_count"))
                .ignoreUnknownIncludes()
                .build();

        BaseQuery<Order> parsed = read(lenient, "include", "nope,details_count,details");

        assertThat(parsed.computed()).hasSize(1);
        assertThat(parsed.includes()).hasSize(1);
    }

    @Test
    void theQueryOfARootValueIsBoundToTheEntity() {
        Recording rule = new Recording();

        QueryDeclaration.of(Order.class).includables(CustomComputed.<Order, Object>of("n", rule)).build();

        assertThat(rule.bound).containsExactly(Order.class);
    }

    @Test
    void theQueryOfARelationValueIsBoundToTheRelatedEntity() {
        Recording rule = new Recording();

        QueryDeclaration.of(Order.class)
                .includables(bind("details"))
                .includables("details", CustomComputed.<Order, Object>of("n", rule))
                .build();

        assertThat(rule.bound).containsExactly(OrderDetail.class);
    }

    @Test
    void aQueryThatRefusesItsEntityStopsTheDeclaration() {
        ComputedQuery refuses = new ComputedQuery() {
            @Override
            public void bind(PathModel paths) {
                throw new IllegalArgumentException("no such path");
            }
        };

        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(CustomComputed.<Order, Object>of("n", refuses))
                        .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("no such path");
    }

    @Test
    void valuesOfARelationThatIsNotDeclaredAreRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables("details", value("max_quantity"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("computations of an undeclared relation: details");
    }

    @Test
    void onlyValuesCanBeDeclaredUnderARelation() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(bind("details"))
                        .includables("details", bind("quantity")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("only computations can be declared under a relation: details");
    }

    @Test
    void aValueDeclaredTwiceUnderTheSameRelationIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(bind("details"))
                        .includables("details", value("n"), value("n"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("computation declared twice: details.n");
    }

    @Test
    void aValueAndARelationCannotShareAName() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).includables(value("details"), bind("details")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("include declared twice: details");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).includables(bind("details"), value("details")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("include declared twice: details");
    }

    @Test
    void twoValuesCannotShareAName() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).includables(value("n"), value("n")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("include declared twice: n");
    }

    @Test
    void aSameNameIsAllowedAtTheRootAndUnderARelation() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .includables(bind("details"), value("n"))
                .includables("details", value("n"))
                .build();

        BaseQuery<Order> parsed = read(query, "include", "n,details,details.n");

        assertThat(parsed.computed()).hasSize(1);
        assertThat(parsed.computedRelations().get(0).computed()).hasSize(1);
    }

    @Test
    void anIncludeThatEndsOnAnAttributeIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).includables(bind("name", "customer.companyName")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("an include must be a relation: name");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).includables(bind("freight")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("an include must be a relation: freight");
    }
}
