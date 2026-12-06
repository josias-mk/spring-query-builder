package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import com.example.northwind.order.OrderSummary;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.util.Optional;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class FluentQueryTests extends IntegrationTestBase {

    @Test
    void firstFollowsTheSortOfTheQuery() {
        ParsedQuery<Order> query = order();

        Optional<Order> first = orders.findBy(Translator.of(query).filters(), q -> q.sortBy(Translator.of(query).sort()).first());

        assertThat(first).map(Order::getId).contains(12);
    }

    @Test
    void countIgnoresTheLoadingOfARelation() {
        ParsedQuery<Order> query = order("include", "customer");

        long total = orders.findBy(Translator.of(query).filters(), q -> q.count());

        assertThat(total).isEqualTo(12);
        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(sql).doesNotContain("join"));
    }

    @Test
    void countIgnoresTheLoadingOfAList() {
        ParsedQuery<Order> query = order("include", "details");

        long total = orders.findBy(Translator.of(query).filters(), q -> q.count());

        assertThat(total).isEqualTo(12);
        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(sql).doesNotContain("join"));
    }

    @Test
    void existsIgnoresTheLoadingOfARelation() {
        ParsedQuery<Order> known = order("include", "customer", "filter[customer]", "HANAR");
        ParsedQuery<Order> unknown = order("include", "customer", "filter[customer]", "UNKNOWN");

        boolean knownExists = orders.findBy(Translator.of(known).filters(), q -> q.exists());
        boolean unknownExists = orders.findBy(Translator.of(unknown).filters(), q -> q.exists());

        assertThat(knownExists).isTrue();
        assertThat(unknownExists).isFalse();
    }

    @Test
    void anEntityPageWithAnIncludeHasTheRightTotal() {
        ParsedQuery<Order> query = order("include", "customer");

        Page<Order> page = orders.findBy(Translator.of(query).filters(), q -> q.sortBy(Translator.of(query).sort()).page(PageRequest.of(0, 3)));

        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(orderIdsOf(page.getContent())).containsExactly(12, 11, 10);
        assertThat(page.getContent()).allMatch(order -> Hibernate.isInitialized(order.getCustomer()));
    }

    @Test
    void aProjectedPageHasTheRightTotal() {
        ParsedQuery<Order> query = order();

        Page<OrderSummary> page = orders.findBy(
                Translator.of(query).filters(), q -> q.as(OrderSummary.class).sortBy(Translator.of(query).sort()).page(PageRequest.of(0, 3)));

        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).extracting(OrderSummary::getId).containsExactly(12, 11, 10);
    }

    @Test
    void aProjectedPageIgnoresTheLoadingOfARelation() {
        ParsedQuery<Order> query = order("include", "customer");

        Page<OrderSummary> page = orders.findBy(
                Translator.of(query).filters(), q -> q.as(OrderSummary.class).sortBy(Translator.of(query).sort()).page(PageRequest.of(0, 3)));

        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).hasSize(3);
        assertThat(Database.sql()).noneMatch(sql -> sql.contains("join customers"));
    }
}
