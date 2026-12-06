package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class IncludeNestedTests extends IntegrationTestBase {

    private List<Order> found(String... keysAndValues) {
        ParsedQuery<Order> query = order(keysAndValues);
        return orders.findAll(Translator.of(query).filters(), Translator.of(query).sort());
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
    void aRelationOfAListCostsOneQueryPerLevelForThePage() {
        Page<Order> page = orderPage(0, 4, "include", "details_product", "sort", "order_date");

        assertThat(orderIdsOf(page.getContent())).containsExactly(1, 2, 3, 4);
        assertThat(page.getContent())
                .extracting(order -> order.getDetails().stream().map(detail -> detail.getProduct().getName()).sorted().toList())
                .containsExactly(List.of("Chai", "Ikura"), List.of("Carnarvon Tigers", "Chang", "Konbu"), List.of("Aniseed Syrup"),
                        List.of("Chai", "Soy Sauce"));
        assertThat(Database.statements()).isEqualTo(4);
    }

    @Test
    void aNameWithADotLoadsTheRelationOfAList() {
        UrlQueryDeclaration<Order> declaration = UrlQuery.of(Jpa.model(Order.class))
                .includables(
                        UrlQuery.bind("details"),
                        UrlQuery.bind("details.product"))
                .build();
        ParsedQuery<Order> query = read(declaration, "include", "details.product");

        Page<Order> page = orders.findAll(Translator.of(query).filters(), PageRequest.of(0, 4, Sort.by("id")));

        assertThat(query.includes("details")).isTrue();
        assertThat(page.getContent())
                .extracting(order -> order.getDetails().stream().map(detail -> detail.getProduct().getName()).sorted().toList())
                .containsExactly(List.of("Chai", "Ikura"), List.of("Carnarvon Tigers", "Chang", "Konbu"), List.of("Aniseed Syrup"),
                        List.of("Chai", "Soy Sauce"));
        assertThat(Database.statements()).isEqualTo(4);
    }

    @Test
    void aRelationThreeLevelsDeepCostsOneQueryPerLevel() {
        Page<Order> page = orderPage(0, 4, "include", "details_product_category", "sort", "order_date");

        assertThat(page.getContent()).flatExtracting(Order::getDetails)
                .extracting(detail -> detail.getProduct().getCategory().getName())
                .doesNotContainNull();
        assertThat(Database.statements()).isEqualTo(5);
    }

    @Test
    void thePageQueryJoinsNoList() {
        orderPage(0, 4, "include", "details,details_product,details_product_category", "sort", "order_date");

        assertThat(Database.sql().get(0)).doesNotContain("order_details");
    }
}
