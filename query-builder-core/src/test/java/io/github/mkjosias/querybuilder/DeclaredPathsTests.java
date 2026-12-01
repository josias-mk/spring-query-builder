package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.entry.Entries.property;
import static io.github.mkjosias.querybuilder.entry.Entries.rule;
import static io.github.mkjosias.querybuilder.filter.FilterRules.allMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.anyMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.filter.FilterRules.eq;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.entry.CustomIncludeEntry;
import io.github.mkjosias.querybuilder.entry.CustomValueEntry;
import io.github.mkjosias.querybuilder.model.Customer;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.model.OrderDetail;
import io.github.mkjosias.querybuilder.value.DeclaredPath;
import io.github.mkjosias.querybuilder.value.ValueRule;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeclaredPathsTests {

    private static final class Pathful implements ValueRule {

        private final String path;

        private Pathful(String path) {
            this.path = path;
        }

        @Override
        public List<String> paths() {
            return List.of(path);
        }
    }

    private static List<DeclaredPath> paths(UrlQuery<Order> query) {
        return query.declaredPaths();
    }

    @Test
    void aFilterOnAPropertyDeclaresItsPath() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(property("freight"), property("city", "customer.address.city"))
                .build();

        assertThat(paths(query))
                .containsExactly(
                        new DeclaredPath(Order.class, "freight", "filter freight"),
                        new DeclaredPath(Order.class, "customer.address.city", "filter city"));
    }

    @Test
    void theRulesOfTheLibraryDeclareTheirPaths() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(
                        rule("search", anyMatch(contains("customer.companyName"), eq("freight"))),
                        rule("both", allMatch(eq("customer.id"), eq("employee.lastName"))))
                .build();

        assertThat(paths(query))
                .extracting(DeclaredPath::origin, DeclaredPath::path)
                .containsExactly(
                        tuple("filter search", "customer.companyName"),
                        tuple("filter search", "freight"),
                        tuple("filter both", "customer.id"),
                        tuple("filter both", "employee.lastName"));
    }

    @Test
    void aRuleWrittenAsCodeDeclaresNothing() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(rule("shipped", (raw, conversion) -> new Comparison<Order>("freight", Operator.IS, List.of(raw))))
                .build();

        assertThat(paths(query)).isEmpty();
    }

    @Test
    void aFilterThatFixesItsComparisonDeclaresItsPath() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .filterable(property("freight_over", "freight").compare(Operator.GREATER_THAN))
                .build();

        assertThat(paths(query)).containsExactly(new DeclaredPath(Order.class, "freight", "filter freight_over"));
    }

    @Test
    void sortsRelationsAndFieldsDeclareTheirPaths() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .sortable(property("company", "customer.companyName"))
                .includable(property("customer"), property("details"))
                .selectable(property("id"), property("total", "freight"))
                .build();

        assertThat(paths(query))
                .containsExactly(
                        new DeclaredPath(Order.class, "customer.companyName", "sort company"),
                        new DeclaredPath(Order.class, "customer", "include customer"),
                        new DeclaredPath(Order.class, "details", "include details"),
                        new DeclaredPath(Order.class, "id", "field id"),
                        new DeclaredPath(Order.class, "freight", "field total"));
    }

    @Test
    void theFieldsOfARelationStartFromTheRelatedEntity() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .includable(property("customer"))
                .selectable("customer", property("id"), property("company_name", "companyName"))
                .build();

        assertThat(paths(query))
                .contains(
                        new DeclaredPath(Customer.class, "id", "field customer.id"),
                        new DeclaredPath(Customer.class, "companyName", "field customer.company_name"));
    }

    @Test
    void aRelationOfYourOwnDeclaresNothing() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .includable(new CustomIncludeEntry<Order>("shipped", new Object()))
                .build();

        assertThat(paths(query)).isEmpty();
    }

    @Test
    void theValuesOfTheRootAndOfARelationDeclareTheirPaths() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .includable(property("details"), new CustomValueEntry<Order>("n", new Pathful("details")))
                .includable("details", new CustomValueEntry<Order>("m", new Pathful("quantity")))
                .build();

        assertThat(paths(query))
                .contains(
                        new DeclaredPath(Order.class, "details", "include n"),
                        new DeclaredPath(OrderDetail.class, "quantity", "include details.m"));
    }

    @Test
    void aValueWithoutAPathDeclaresNothing() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .includable(new CustomValueEntry<Order>("n", new ValueRule() {}))
                .build();

        assertThat(paths(query)).isEmpty();
    }

    @Test
    void anEmptyDeclarationDeclaresNothing() {
        assertThat(paths(UrlQuery.of(Order.class).build())).isEmpty();
    }
}
