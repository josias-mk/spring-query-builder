package io.github.mkjosias.querybuilder.include;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.utils.OrderQueries.read;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.util.List;
import java.util.Map;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;

class IncludeTests {

    @Test
    void includesAreSplitBetweenSingleAndList() {
        assertThat(read("include", "customer,details").includes()).extracting("name", "list").containsExactly(
                Tuple.tuple("customer", false),
                Tuple.tuple("details", true));
    }

    @Test
    void noIncludeGivesNoRelation() {
        assertThat(read().includes()).isEmpty();
    }

    @Test
    void aNestedPathIsDeclaredWithItsDottedPath() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .includables(bind("customer_address", "customer.address"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("include", List.of("customer_address")))).includes())
                .extracting("path", "list")
                .containsExactly(Tuple.tuple("customer.address", false));
    }

    @Test
    void aPathThroughAListIsAList() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .includables(bind("lines", "details"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("include", List.of("lines")))).includes())
                .extracting("path", "list")
                .containsExactly(Tuple.tuple("details", true));
    }

    @Test
    void aPathOfSeveralSingleRelationsIsNotAList() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .includables(bind("country", "customer.address"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("include", List.of("country")))).includes())
                .extracting("list")
                .containsExactly(false);
    }
}
