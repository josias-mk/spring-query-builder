package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.utils.OrderQueries.read;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.declaration.CustomSort;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import io.github.mkjosias.querybuilder.sort.SortQuery;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class SortTests {

    @Test
    void theDefaultSortAppliesWhenSortIsAbsent() {
        assertThat(read().sort()).isEqualTo(Sort.by(Sort.Order.desc("orderDate").nullsLast()));
    }

    @Test
    void aSortNameIsDeclaredOnceWhateverItsKind() {
        SortQuery code = new SortQuery() {};
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortables(bind("freight"), bind("freight")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: freight");
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .sortables(new CustomSort<Order, Object>("length", code), new CustomSort<Order, Object>("length", code)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: length");
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortables(bind("freight"), new CustomSort<Order, Object>("freight", code)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: freight");
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortables(new CustomSort<Order, Object>("freight", code), bind("freight")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: freight");
    }

    @Test
    void aSortThroughAListIsRefusedAtDeclaration() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortables(bind("quantity", "details.quantity")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a sort cannot go through a list");
    }

    @Test
    void aSortThroughSingleRelationsIsAccepted() {
        UrlQueryDeclaration<Order> query = UrlQuery.of(Order.class)
                .sortables(bind("company", "customer.companyName"))
                .build();

        assertThat(query.read(Parameters.of(Map.of("sort", List.of("company")))).sort())
                .isEqualTo(Sort.by(Sort.Order.asc("customer.companyName").nullsLast()));
    }

    @Test
    void sortKeepsTheRequestedOrderAndDirection() {
        assertThat(read("sort", "-order_date,freight").sort())
                .isEqualTo(Sort.by(Sort.Order.desc("orderDate").nullsLast(), Sort.Order.asc("freight").nullsLast()));
    }
}
