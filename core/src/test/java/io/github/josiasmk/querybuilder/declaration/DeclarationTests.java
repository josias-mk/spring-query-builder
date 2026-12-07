package io.github.josiasmk.querybuilder.declaration;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.QueryDeclaration.custom;
import static io.github.josiasmk.querybuilder.condition.Operator.AT_LEAST;
import static io.github.josiasmk.querybuilder.condition.Operator.AT_MOST;
import static io.github.josiasmk.querybuilder.condition.Operator.BETWEEN;
import static io.github.josiasmk.querybuilder.condition.Operator.CONTAINS;
import static io.github.josiasmk.querybuilder.condition.Operator.ENDS_WITH;
import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.condition.Operator.IS;
import static io.github.josiasmk.querybuilder.condition.Operator.IS_NOT;
import static io.github.josiasmk.querybuilder.condition.Operator.LESS_THAN;
import static io.github.josiasmk.querybuilder.condition.Operator.STARTS_WITH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.request.Parameters;
import io.github.josiasmk.querybuilder.sort.SortQuery;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.core.PropertyReferenceException;

class DeclarationTests {

    private static BaseQuery<Order> read(QueryDeclaration<Order, ?> query, String key, String value) {
        return query.read(Parameters.of(Map.of(key, List.of(value))));
    }

    @Test
    void aFixedComparisonNeedsNoBrackets() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .filterables(bind("freight_over", "freight").compare(GREATER_THAN))
                .build();

        assertThat(read(query, "filter[freight_over]", "30").condition())
                .contains(new Comparison<Order>("freight", GREATER_THAN, List.of(new BigDecimal("30"))));
        assertThatThrownBy(() -> read(query, "filter[freight_over][gt]", "30"))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void everyFixedComparisonHasItsOperator() {
        Map<Operator, Object> numbers = Map.of(
                IS, new BigDecimal("30"),
                IS_NOT, new BigDecimal("30"),
                GREATER_THAN, new BigDecimal("30"),
                AT_LEAST, new BigDecimal("30"),
                LESS_THAN, new BigDecimal("30"),
                AT_MOST, new BigDecimal("30"));
        numbers.forEach((operator, value) -> {
            QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                    .filterables(bind("fixed", "freight").compare(operator))
                    .build();

            assertThat(read(query, "filter[fixed]", "30").condition())
                    .contains(new Comparison<Order>("freight", operator, List.of(value)));
        });
        for (Operator operator : List.of(CONTAINS, STARTS_WITH, ENDS_WITH)) {
            QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                    .filterables(bind("fixed", "customer.address.city").compare(operator))
                    .build();

            assertThat(read(query, "filter[fixed]", "Ly").condition())
                    .contains(new Comparison<Order>("customer.address.city", operator, List.of("Ly")));
        }
    }

    @Test
    void aComparisonThatNeedsSeveralValuesCannotBeFixed() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).filterables(bind("fixed", "freight").compare(BETWEEN)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between");
    }

    @Test
    void compareCannotBeCombinedWithOperatorsOrSeparator() {
        assertThatThrownBy(() -> bind("freight").operators(GREATER_THAN).compare(LESS_THAN))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("compare cannot be combined");
        assertThatThrownBy(() -> bind("freight").compare(GREATER_THAN).separator(";"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("compare cannot be combined");
    }

    @Test
    void optionsChainOnTheSameBinding() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .filterables(bind("customer", "customer.id").operators(CONTAINS).separator(";"))
                .build();

        assertThat(read(query, "filter[customer]", "ALFKI;BONAP").condition())
                .contains(new Comparison<Order>("customer.id", Operator.IN, List.of("ALFKI", "BONAP")));
        assertThat(read(query, "filter[customer][contains]", "AL").condition())
                .contains(new Comparison<Order>("customer.id", CONTAINS, List.of("AL")));
        assertThatThrownBy(() -> read(query, "filter[customer][starts]", "AL"))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aBindingWithoutAPathReadsTheNameInCamelCase() {
        assertThat(bind("order_date").resolved()).isEqualTo("orderDate");
        assertThat(bind("status").resolved()).isEqualTo("status");
        assertThat(bind("details_product", "details.product").resolved()).isEqualTo("details.product");
    }

    @Test
    void aMisspelledDerivedPathIsRefusedWhenDeclared() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).filterables(bind("order_dat")))
                .isInstanceOf(PropertyReferenceException.class)
                .hasMessageContaining("orderDat");
    }

    @Test
    void aCustomFilterKeepsItsName() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .filterables(custom("shipped", (raw, conversion) -> new Comparison<Order>("shippedDate", Operator.IS_EMPTY, List.of())))
                .build();

        assertThat(read(query, "filter[shipped]", "1").condition())
                .contains(new Comparison<Order>("shippedDate", Operator.IS_EMPTY, List.of()));
    }

    @Test
    void aFilterNameIsDeclaredOnce() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .filterables(bind("freight"), bind("freight").operators(GREATER_THAN)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("freight");
    }

    @Test
    void aSortAndAnIncludeShareTheirNameWithAFilter() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .filterables(bind("customer", "customer.id"))
                .sortables(bind("customer", "customer.companyName"))
                .includables(bind("customer"))
                .build();

        BaseQuery<Order> read = query.read(Parameters.of(Map.of(
                "filter[customer]", List.of("ALFKI"), "sort", List.of("customer"), "include", List.of("customer"))));

        assertThat(read.condition()).isPresent();
        assertThat(read.sort()).isEqualTo(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Order.asc("customer.companyName").nullsLast()));
        assertThat(read.includes()).hasSize(1);
    }

    @Test
    void aNameWithADotIsThePathItself() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .filterables(
                        bind("customer.address.city"),
                        bind("customer.company_name", "customer.companyName"))
                .sortables(bind("customer.address.city"))
                .includables(bind("customer.address"))
                .build();

        assertThat(read(query, "filter[customer.address.city]", "Lyon").condition())
                .contains(new Comparison<Order>("customer.address.city", IS, List.of("Lyon")));
        assertThat(read(query, "filter[customer.company_name]", "Bon app'").condition())
                .contains(new Comparison<Order>("customer.companyName", IS, List.of("Bon app'")));
        assertThat(read(query, "sort", "customer.address.city").sort()).isEqualTo(
                org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Order.asc("customer.address.city").nullsLast()));
        assertThat(read(query, "include", "customer.address").includes()).hasSize(1);
    }

    @Test
    void anAliasWithADotIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).filterables(bind("customer.name", "customer.companyName")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a name with a dot must be the path itself: customer.name");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).filterables(bind("customer.name", "customer.companyName").compare(CONTAINS)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a name with a dot must be the path itself: customer.name");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).sortables(bind("customer.name", "customer.companyName")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a name with a dot must be the path itself: customer.name");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).includables(bind("customer.name", "customer")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a name with a dot must be the path itself: customer.name");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables(bind("order.date", "orderDate")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a name with a dot must be the path itself: order.date");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables("customer", bind("customer.id", "id")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a name with a dot must be the path itself: customer.id");
    }

    @Test
    void aNameOfYourOwnCannotHaveADot() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).filterables(custom("customer.vip", (raw, conversion) -> null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a dot in a name is a path through a relation, a name of your own cannot have one: customer.vip");
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).sortables(new CustomSort<Order, Object>("customer.rank", new SortQuery() {})))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a dot in a name is a path through a relation, a name of your own cannot have one: customer.rank");
    }
}
