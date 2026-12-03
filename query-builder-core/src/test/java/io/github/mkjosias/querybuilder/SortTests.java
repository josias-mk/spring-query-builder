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
        assertThat(read().sort()).isEqualTo(Sort.by(Sort.Order.desc("orderDate")));
    }

    @Test
    void aSortNameIsDeclaredOnceWhateverItsKind() {
        SortQuery code = new SortQuery() {};
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortable(bind("freight"), bind("freight")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: freight");
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .sortable(new CustomSort<Order>("length", code), new CustomSort<Order>("length", code)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: length");
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortable(bind("freight"), new CustomSort<Order>("freight", code)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: freight");
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortable(new CustomSort<Order>("freight", code), bind("freight")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sort declared twice: freight");
    }

    @Test
    void aSortThroughAListIsRefusedAtDeclaration() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).sortable(bind("quantity", "details.quantity")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a sort cannot go through a list");
    }

    @Test
    void aSortThroughSingleRelationsIsAccepted() {
        UrlQuery<Order> query = UrlQuery.of(Order.class)
                .sortable(bind("company", "customer.companyName"))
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
