package io.github.mkjosias.querybuilder.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

class IncludeNestedTests extends IntegrationTestBase {

    private List<Order> found(String... keysAndValues) {
        JpaParsedQuery<Order> query = order(keysAndValues);
        return orders.findAll(query.where(), query.sort());
    }

    @Test
    void aNestedSingleRelationIsLoadedWithTheRows() {
        List<Order> result = found("include", "employee_manager");

        Order order = result.stream().filter(candidate -> candidate.getId() == 3).findFirst().orElseThrow();
        assertThat(Hibernate.isInitialized(order.getEmployee())).isTrue();
        assertThat(Hibernate.isInitialized(order.getEmployee().getManager())).isTrue();
        assertThat(order.getEmployee().getManager().getLastName()).isEqualTo("Buchanan");
        assertThat(result).hasSize(12);
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void aNestedRelationThroughAListIsLoadedWithThePage() {
        Page<Order> page = orderPage(0, 4, "include", "details_product", "sort", "order_date");

        assertThat(orderIdsOf(page.getContent())).containsExactly(1, 2, 3, 4);
        assertThat(page.getContent()).allMatch(order -> Hibernate.isInitialized(order.getDetails()));
        assertThat(page.getContent()).flatExtracting(Order::getDetails)
                .allMatch(detail -> Hibernate.isInitialized(detail.getProduct()));
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void aRelationThreeLevelsDeepIsLoadedWithThePage() {
        Page<Order> page = orderPage(0, 4, "include", "details_product_category", "sort", "order_date");

        assertThat(page.getContent()).flatExtracting(Order::getDetails)
                .allMatch(detail -> Hibernate.isInitialized(detail.getProduct().getCategory()));
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void severalPathsThatShareAPrefixShareTheirJoin() {
        Page<Order> page = orderPage(0, 4, "include", "details,details_product,details_product_category", "sort", "order_date");

        assertThat(page.getContent()).flatExtracting(Order::getDetails)
                .allMatch(detail -> Hibernate.isInitialized(detail.getProduct().getCategory()));
        assertThat(Database.sql().get(0).split("join order_details", -1)).hasSize(2);
    }
}
