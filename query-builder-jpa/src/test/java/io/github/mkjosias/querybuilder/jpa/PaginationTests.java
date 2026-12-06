package io.github.mkjosias.querybuilder.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;

class PaginationTests extends IntegrationTestBase {

    private static boolean isCount(String sql) {
        return sql.contains("count(");
    }

    @Test
    void theTotalDoesNotDependOnThePage() {
        assertThat(orderIdsOf(orderPage(0, 5).getContent())).containsExactly(12, 11, 10, 9, 8);
        assertThat(orderIdsOf(orderPage(1, 5).getContent())).containsExactly(7, 6, 5, 4, 3);
        assertThat(orderIdsOf(orderPage(2, 5).getContent())).containsExactly(2, 1);
        assertThat(orderPage(0, 5).getTotalElements()).isEqualTo(12);
        assertThat(orderPage(2, 5).getTotalElements()).isEqualTo(12);
    }

    @Test
    void theTotalCountsOnlyTheFilteredRows() {
        Page<Order> page = orderPage(1, 4, "filter[shipper]", "Speedy Express");

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(orderIdsOf(page.getContent())).containsExactly(3, 1);
    }

    @Test
    void aFilterOnARelationDoesNotChangeTheTotal() {
        Page<Order> page = orderPage(0, 2, "filter[country]", "France");

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(orderIdsOf(page.getContent())).containsExactly(12, 9);
    }

    @Test
    void anIncludeOfSingleRelationsLoadsThemButIsIgnoredByTheCount() {
        Page<Order> page = orderPage(0, 5, "include", "customer,employee,shipper");

        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(orderIdsOf(page.getContent())).containsExactly(12, 11, 10, 9, 8);
        assertThat(page.getContent()).allMatch(order -> Hibernate.isInitialized(order.getCustomer()));
        assertThat(Database.statements()).isEqualTo(2);
        assertThat(Database.sql()).filteredOn(PaginationTests::isCount).singleElement().satisfies(sql -> assertThat(sql).doesNotContain("join"));
        assertThat(Database.sql()).filteredOn(sql -> !isCount(sql)).singleElement().satisfies(sql -> {
            assertThat(sql).contains("join customers");
            assertThat(sql).contains("join employees");
            assertThat(sql).contains("join shippers");
        });
    }

    @Test
    void anIncludeCombinedWithAFilterKeepsTheTotalOfTheFilter() {
        Page<Order> page = orderPage(0, 2, "include", "customer", "filter[customer]", "ALFKI");

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(orderIdsOf(page.getContent())).containsExactly(11, 2);
    }

    @Test
    void anIncludeOfAListLoadsItAndDoesNotChangeTheTotal() {
        Page<Order> page = orderPage(0, 5, "include", "details");

        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).hasSize(5);
        assertThat(page.getContent()).allMatch(order -> !order.getDetails().isEmpty());
        assertThat(Database.statements()).isEqualTo(3);
        assertThat(Database.sql()).filteredOn(PaginationTests::isCount).singleElement().satisfies(sql -> assertThat(sql).doesNotContain("join"));
    }

    @Test
    void aFilterThroughAListCountsEachOrderOnce() {
        Page<Order> page = orderPage(0, 10, "filter[category][some]", "Seafood");

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(orderIdsOf(page.getContent())).containsExactlyInAnyOrder(1, 2, 5, 8, 9, 12);
    }

    @Test
    void aFilterThroughAListCountsEachOrderOnceWhenThePageIsFull() {
        Page<Order> page = orderPage(0, 4, "filter[category][some]", "Seafood");

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(page.getContent()).hasSize(4);
    }

    @Test
    void aFilterThroughAListAndASortOnARelationKeepTheFullPage() {
        Page<Order> page = orderPage(0, 4, "filter[category][some]", "Seafood", "sort", "company,order_date");

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(orderIdsOf(page.getContent())).containsExactly(8, 9, 1, 2);
    }

    @Test
    void anEmptyResultHasAZeroTotal() {
        Page<Order> page = orderPage(0, 5, "filter[customer]", "UNKNOWN");

        assertThat(page.getTotalElements()).isZero();
        assertThat(page.getContent()).isEmpty();
    }
}
