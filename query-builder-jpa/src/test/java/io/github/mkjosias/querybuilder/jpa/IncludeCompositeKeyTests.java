package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.OrderDetail;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class IncludeCompositeKeyTests extends IntegrationTestBase {

    private List<OrderDetail> lines(String... keysAndValues) {
        ParsedQuery<OrderDetail> query = read(Queries.ORDER_LINES, keysAndValues);
        return repository(OrderDetail.class).findAll(Translator.of(query).filters(), Translator.of(query).sort());
    }

    private static List<String> keys(List<OrderDetail> lines) {
        return lines.stream().map(line -> line.getId().getOrderId() + "-" + line.getId().getProductId()).toList();
    }

    @Test
    void everyRowOfAnEntityWithACompositeKeyIsRead() {
        assertThat(lines()).hasSize(24);
    }

    @Test
    void aFilterThroughTwoRelationsKeepsTheRightRows() {
        assertThat(keys(lines("filter[category]", "Seafood")))
                .containsExactlyInAnyOrder("1-4", "5-4", "9-4", "2-5", "8-5", "12-5", "2-7", "5-7", "9-7");
    }

    @Test
    void aFilterThroughTheOwnerOfTheRowKeepsTheRightRows() {
        assertThat(keys(lines("filter[customer]", "FRUIT")))
                .containsExactlyInAnyOrder("7-1", "7-3", "8-5", "8-8", "9-4", "9-7", "9-2");
    }

    @Test
    void aComparisonOnAValueOfTheRow() {
        assertThat(keys(lines("filter[quantity_over]", "10"))).containsExactlyInAnyOrder("1-1", "2-5", "7-1", "8-5");
    }

    @Test
    void includeLoadsTheRelationsOfAnEntityWithACompositeKey() {
        List<OrderDetail> result = lines("include", "product,order");

        assertThat(result).hasSize(24);
        assertThat(result).allMatch(line -> Hibernate.isInitialized(line.getProduct()));
        assertThat(result).allMatch(line -> Hibernate.isInitialized(line.getOrder()));
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void aPageSortedOnARelationKeepsTheTotal() {
        ParsedQuery<OrderDetail> query = read(Queries.ORDER_LINES, "filter[category]", "Seafood", "include", "product", "sort", "product,order");

        Page<OrderDetail> page = repository(OrderDetail.class).findAll(Translator.of(query).filters(), PageRequest.of(0, 4, Translator.of(query).sort()));

        assertThat(page.getTotalElements()).isEqualTo(9);
        assertThat(keys(page.getContent())).containsExactly("2-7", "5-7", "9-7", "1-4");
    }
}
