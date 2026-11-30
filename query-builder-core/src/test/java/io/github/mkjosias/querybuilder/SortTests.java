package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.entry.Entries.property;
import static io.github.mkjosias.querybuilder.utils.OrderQueries.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class SortTests {

    @Test
    void theDefaultSortAppliesWhenSortIsAbsent() {
        assertThat(read().sort()).isEqualTo(Sort.by(Sort.Order.desc("orderDate")));
    }

    @Test
    void aSortThroughAListIsRefusedAtDeclaration() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortable(property("quantity", "details.quantity")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a sort cannot go through a list");
    }

    @Test
    void aSortThroughSingleRelationsIsAccepted() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .sortable(property("company", "customer.companyName"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("sort", List.of("company")))).sort())
                .isEqualTo(Sort.by(Sort.Order.asc("customer.companyName")));
    }

    @Test
    void sortKeepsTheRequestedOrderAndDirection() {
        assertThat(read("sort", "-order_date,freight").sort())
                .isEqualTo(Sort.by(Sort.Order.desc("orderDate"), Sort.Order.asc("freight")));
    }
}
