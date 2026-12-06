package io.github.mkjosias.querybuilder.jpa.criteria;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SameRowTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Order> ORDERS = UrlQuery.of(Jpa.model(Order.class))
            .filterables(
                    bind("product", "details.product.name"),
                    bind("category", "details.product.category.name"),
                    bind("quantity", "details.quantity"),
                    bind("country", "customer.address.country"))
            .build();

    private List<Integer> ids(Map<String, List<String>> parameters) {
        ParsedQuery<Order> query = ORDERS.read(parameters);
        return orders.findAll(Translator.of(query).filters()).stream().map(Order::getId).sorted().toList();
    }

    private List<Integer> sameLine(String where) {
        entityManager.clear();
        return entityManager
                .createQuery("select distinct d.order.id from OrderDetail d where " + where + " order by d.order.id", Integer.class)
                .getResultList();
    }

    @Test
    void twoFiltersThroughTheSameListMatchTheSameLine() {
        assertThat(sameLine("d.product.name = 'Chai' and d.product.category.name = 'Seafood'")).isEmpty();
        assertThat(ids(Map.of("filter[product][some]", List.of("Chai"), "filter[category][some]", List.of("Seafood")))).isEmpty();
    }

    @Test
    void twoFiltersOnTheSameLineKeepTheOrdersThatHaveSuchALine() {
        assertThat(ids(Map.of("filter[product][some]", List.of("Chai"), "filter[category][some]", List.of("Beverages"))))
                .isEqualTo(sameLine("d.product.name = 'Chai' and d.product.category.name = 'Beverages'"))
                .isNotEmpty();
    }

    @Test
    void aRangeOnAListIsOneLineBetweenTheBounds() {
        for (int[] bounds : new int[][] {{1, 5}, {5, 10}, {10, 30}, {2, 4}}) {
            Map<String, List<String>> parameters = Map.of(
                    "filter[quantity][some][gt]", List.of(String.valueOf(bounds[0])),
                    "filter[quantity][some][lt]", List.of(String.valueOf(bounds[1])));

            assertThat(ids(parameters))
                    .as("between %d and %d", bounds[0], bounds[1])
                    .isEqualTo(sameLine("d.quantity > " + bounds[0] + " and d.quantity < " + bounds[1]));
        }
    }

    @Test
    void aFilterOutsideTheListStaysAnotherCondition() {
        List<Integer> chai = ids(Map.of("filter[product][some]", List.of("Chai")));
        List<Integer> france = ids(Map.of("filter[country]", List.of("France")));

        assertThat(ids(Map.of("filter[product][some]", List.of("Chai"), "filter[country]", List.of("France"))))
                .isEqualTo(chai.stream().filter(france::contains).toList());
    }

    @Test
    void anyMatchKeepsItsOrWithoutBeingGrouped() {
        UrlQueryDeclaration<Order> either = UrlQuery.of(Jpa.model(Order.class))
                .filterables(
                        UrlQuery.anyMatch(
                                "either",
                                io.github.mkjosias.querybuilder.filter.FilterRules.eq("details.product.name"),
                                io.github.mkjosias.querybuilder.filter.FilterRules.eq("details.product.category.name")))
                .build();

        List<Integer> found = orders.findAll(Translator.of(either.read(Map.of("filter[either]", List.of("Chai")))).filters()).stream()
                .map(Order::getId)
                .sorted()
                .toList();

        assertThat(found).isEqualTo(sameLine("d.product.name = 'Chai' or d.product.category.name = 'Chai'"));
    }
}
