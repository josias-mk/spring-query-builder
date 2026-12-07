package io.github.josiasmk.querybuilder.include;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.utils.OrderQueries.read;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.request.Parameters;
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
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .includables(bind("customer_address", "customer.address"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("include", List.of("customer_address")))).includes())
                .extracting("path", "list")
                .containsExactly(Tuple.tuple("customer.address", false));
    }

    @Test
    void aPathThroughAListIsAList() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .includables(bind("lines", "details"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("include", List.of("lines")))).includes())
                .extracting("path", "list")
                .containsExactly(Tuple.tuple("details", true));
    }

    @Test
    void aPathOfSeveralSingleRelationsIsNotAList() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Order.class)
                .includables(bind("country", "customer.address"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("include", List.of("country")))).includes())
                .extracting("list")
                .containsExactly(false);
    }
}
