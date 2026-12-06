package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.math.BigDecimal;
import java.util.List;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

class SessionFilterTests extends IntegrationTestBase {

    private void onlyFreightFrom(String minimum) {
        entityManager.unwrap(Session.class).enableFilter("minFreight").setParameter("min", new BigDecimal(minimum));
    }

    private void onlyQuantityFrom(int minimum) {
        entityManager.unwrap(Session.class).enableFilter("minQuantity").setParameter("min", minimum);
    }

    @Test
    void aFilterOfTheSessionAppliesToTheRows() {
        onlyFreightFrom("20");

        assertThat(orderIds()).containsExactlyInAnyOrder(1, 2, 5, 7, 8, 10, 12);
    }

    @Test
    void aFilterOfTheSessionAppliesToTheTotalOfAPage() {
        onlyFreightFrom("20");

        Page<Order> page = orderPage(0, 3);

        assertThat(page.getTotalElements()).isEqualTo(7);
        assertThat(orderIdsOf(page.getContent())).containsExactly(12, 10, 8);
    }

    @Test
    void aFilterOfTheCollectionAppliesToALoadedListWithoutPage() {
        onlyQuantityFrom(2);
        ParsedQuery<Order> query = order("include", "details", "filter[customer]", "ALFKI", "sort", "order_date");

        List<Order> result = orders.findAll(Translator.of(query).filters(), Translator.of(query).sort());

        assertThat(orderIdsOf(result)).containsExactly(1, 2, 11);
        assertThat(result).extracting(order -> order.getDetails().size()).containsExactly(2, 2, 2);
    }

    @Test
    void aFilterOfTheCollectionAppliesToTheListsOfAPage() {
        onlyQuantityFrom(2);

        Page<Order> page = orderPage(0, 4, "include", "details", "sort", "order_date");

        assertThat(orderIdsOf(page.getContent())).containsExactly(1, 2, 3, 4);
        assertThat(page.getContent()).extracting(order -> order.getDetails().size()).containsExactly(2, 2, 1, 2);
    }

    @Test
    void aFilterOfTheSessionAppliesToAFilterThroughAList() {
        onlyQuantityFrom(5);

        assertThat(orderIds("filter[category][some]", "Seafood")).containsExactlyInAnyOrder(2, 5, 8, 12);
    }

    @Test
    void withoutTheFilterOfTheSessionNothingIsRestricted() {
        assertThat(orderIds()).hasSize(12);
    }
}
