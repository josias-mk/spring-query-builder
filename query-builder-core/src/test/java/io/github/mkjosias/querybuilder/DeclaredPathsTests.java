package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.UrlQuery.allMatch;
import static io.github.mkjosias.querybuilder.UrlQuery.anyMatch;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.UrlQuery.custom;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.filter.FilterRules.eq;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.mkjosias.querybuilder.computed.ComputedQuery;
import io.github.mkjosias.querybuilder.computed.DeclaredPath;
import io.github.mkjosias.querybuilder.condition.Comparison;
import io.github.mkjosias.querybuilder.condition.Operator;
import io.github.mkjosias.querybuilder.declaration.CustomComputed;
import io.github.mkjosias.querybuilder.model.Customer;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.model.OrderDetail;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeclaredPathsTests {

    private static final class Pathful implements ComputedQuery {

        private final String path;

        private Pathful(String path) {
            this.path = path;
        }

        @Override
        public List<String> paths() {
            return List.of(path);
        }
    }

    private static List<DeclaredPath> paths(UrlQueryDeclaration<Order> query) {
        return query.declaredPaths();
    }

    @Test
    void aFilterOnAPropertyDeclaresItsPath() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .filterables(bind("freight"), bind("city", "customer.address.city"))
                .build();

        assertThat(paths(query))
                .containsExactly(
                        new DeclaredPath(Order.class, "freight", "filter freight"),
                        new DeclaredPath(Order.class, "customer.address.city", "filter city"));
    }

    @Test
    void theQueriesOfTheLibraryDeclareTheirPaths() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .filterables(
                        anyMatch("search", contains("customer.companyName"), eq("freight")),
                        allMatch("both", eq("customer.id"), eq("employee.lastName")))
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
    void aQueryWrittenAsCodeDeclaresNothing() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .filterables(custom("shipped", (raw, conversion) -> new Comparison<Order>("freight", Operator.IS, List.of(raw))))
                .build();

        assertThat(paths(query)).isEmpty();
    }

    @Test
    void aFilterThatFixesItsComparisonDeclaresItsPath() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .filterables(bind("freight_over", "freight").compare(Operator.GREATER_THAN))
                .build();

        assertThat(paths(query)).containsExactly(new DeclaredPath(Order.class, "freight", "filter freight_over"));
    }

    @Test
    void sortsRelationsAndFieldsDeclareTheirPaths() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .sortables(bind("company", "customer.companyName"))
                .includables(bind("customer"), bind("details"))
                .selectables(bind("id"), bind("total", "freight"))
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
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .includables(bind("customer"))
                .selectables("customer", bind("id"), bind("company_name", "companyName"))
                .build();

        assertThat(paths(query))
                .contains(
                        new DeclaredPath(Customer.class, "id", "field customer.id"),
                        new DeclaredPath(Customer.class, "companyName", "field customer.company_name"));
    }

    @Test
    void theValuesOfTheRootAndOfARelationDeclareTheirPaths() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .includables(bind("details"), CustomComputed.<Order, Object>of("n", new Pathful("details")))
                .includables("details", CustomComputed.<Order, Object>of("m", new Pathful("quantity")))
                .build();

        assertThat(paths(query))
                .contains(
                        new DeclaredPath(Order.class, "details", "include n"),
                        new DeclaredPath(OrderDetail.class, "quantity", "include details.m"));
    }

    @Test
    void aValueWithoutAPathDeclaresNothing() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .includables(CustomComputed.<Order, Object>of("n", new ComputedQuery() {}))
                .build();

        assertThat(paths(query)).isEmpty();
    }

    @Test
    void anEmptyDeclarationDeclaresNothing() {
        assertThat(paths(UrlQuery.of(Order.class).build())).isEmpty();
    }
}
