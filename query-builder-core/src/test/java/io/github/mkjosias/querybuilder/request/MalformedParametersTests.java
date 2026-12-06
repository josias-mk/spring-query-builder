package io.github.mkjosias.querybuilder.request;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.utils.OrderQueries.read;
import static io.github.mkjosias.querybuilder.utils.OrderQueries.readAll;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.model.Order;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Sort;

class MalformedParametersTests {

    @ParameterizedTest
    @ValueSource(strings = {
        "filter[customer][eq][extra]", "filter[]", "filter[customer", "filter[customer]x",
        "sort[]", "sort[0]", "include[]", "include[0][x]", "fields[]", "fields[customer][x]"
    })
    void aMisspeltParameterIsRefusedInsteadOfBeingLeftOut(String key) {
        assertThatThrownBy(() -> read(key, "ALFKI"))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> assertThat(e.status()).isEqualTo(400));
    }

    @Test
    void aMisspeltParameterFollowsTheOptionThatIgnoresTheUnknownOnes() {
        UrlQueryDeclaration<Order> lenient = UrlQuery.of(Order.class)
                .filterables(bind("customer", "customer.id"))
                .ignoreUnknownFilters()
                .ignoreUnknownSorts()
                .ignoreUnknownIncludes()
                .build();

        ParsedQuery<Order> query = lenient.read(Parameters.of(Map.of(
                "filter[customer][eq][extra]", List.of("ALFKI"),
                "sort[]", List.of("freight"),
                "include[]", List.of("customer"))));

        assertThat(query.condition()).isEmpty();
        assertThat(query.sort().isUnsorted()).isTrue();
        assertThat(query.includes()).isEmpty();
    }

    @Test
    void aParameterOfAnotherFeatureIsLeftAlone() {
        assertThat(read("page", "2", "sorted", "x", "filtering", "y", "filter", "z").condition()).isEmpty();
    }

    @Test
    void aRepeatedSortKeepsEveryValue() {
        ParsedQuery<Order> query = readAll(Map.of("sort", List.of("freight", "order_date")));

        assertThat(query.sort())
                .isEqualTo(Sort.by(Sort.Order.asc("freight").nullsLast(), Sort.Order.asc("orderDate").nullsLast()));
    }

    @Test
    void aRepeatedIncludeKeepsEveryValue() {
        ParsedQuery<Order> query = readAll(Map.of("include", List.of("customer", "details")));

        assertThat(query.includes()).extracting(include -> include.name()).containsExactly("customer", "details");
    }

    @Test
    void aRelationAskedTwiceIsLoadedOnce() {
        assertThat(read("include", "customer,customer").includes())
                .extracting(include -> include.name())
                .containsExactly("customer");
    }

    @Test
    void aSortAskedTwiceCountsOnceWithTheFirstDirection() {
        assertThat(read("sort", "-freight,order_date,freight").sort())
                .isEqualTo(Sort.by(Sort.Order.desc("freight").nullsLast(), Sort.Order.asc("orderDate").nullsLast()));
    }
}
