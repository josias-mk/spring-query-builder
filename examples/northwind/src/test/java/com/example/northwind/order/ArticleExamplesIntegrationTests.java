package com.example.northwind.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArticleExamplesIntegrationTests extends AbstractApiIntegrationTests {

    private static <T> List<T> read(DocumentContext json, String path) {
        return json.read(path);
    }

    @Test
    void aSearchReadsTheCustomerAndTheEmployee() throws Exception {
        DocumentContext json = answer(200, "/orders", "filter[search]", "ha", "include", "customer,employee");

        assertThat(read(json, "$.content[*].id")).containsExactly(11, 10, 8, 6, 5);
        assertThat(read(json, "$.content[*].customer.companyName")).containsExactly(
                "Alfreds Futterkiste", "Hanari Carnes", "100% Fruit_Market", "Ernst Handel", "Ernst Handel");
        assertThat(read(json, "$.content[*].employee")).containsExactly("Buchanan", "Davolio", "Buchanan", "King");
        assertThat(read(json, "$.content[?(@.id==6)].employee")).isEmpty();
    }

    @Test
    void eachOperatorReturnsTheValuesItCompares() throws Exception {
        DocumentContext between = answer(200, "/orders", "filter[order_date][between]", "2026-02-01,2026-03-31");
        assertThat(read(between, "$.content[*].orderDate"))
                .containsExactly("2026-03-15", "2026-03-03", "2026-02-20", "2026-02-05");

        DocumentContext in = answer(200, "/orders", "filter[status][in]", "NEW,CANCELLED");
        assertThat(read(in, "$.content[*].id")).containsExactly(12, 9, 6, 4);
        assertThat(read(in, "$.content[*].status")).containsExactly("NEW", "NEW", "CANCELLED", "NEW");

        DocumentContext starts = answer(200, "/orders", "filter[city][starts]", "ly", "include", "customer");
        assertThat(read(starts, "$.content[*].id")).containsExactly(9, 8, 7);
        assertThat(read(starts, "$.content[*].customer.city")).containsExactly("Lyon", "Lyon", "Lyon");

        DocumentContext freight = answer(200, "/orders", "filter[freight][gt]", "30");
        assertThat(read(freight, "$.content[*].id")).containsExactly(12, 10, 8, 5, 2);
        assertThat(read(freight, "$.content[*].freight")).containsExactly(70.0, 33.1, 45.3, 140.0, 61.02);

        DocumentContext notShipped = answer(200, "/orders", "filter[shipped_date][null]", "true");
        assertThat(read(notShipped, "$.content[*].id")).containsExactly(12, 9, 6, 4);
        assertThat(read(notShipped, "$.content[*].shippedDate")).hasSize(4).containsOnlyNulls();
    }

    @Test
    void theIntroductionUrlWithAFreightOperatorKeepsTheSameThreeOrders() throws Exception {
        DocumentContext json = answer(200, "/orders", "filter[status]", "SHIPPED", "filter[country]", "France",
                "filter[freight][gt]", "10", "sort", "-order_date", "include", "customer,details");

        assertThat(read(json, "$.content[*].id")).containsExactly(8, 7, 3);
        assertThat(read(json, "$.content[*].freight")).containsExactly(45.3, 22.0, 12.5);
    }

    @Test
    void ownFiltersReturnTheirOrders() throws Exception {
        DocumentContext place = answer(200, "/orders", "filter[place]", "France:Lyon", "include", "customer");
        assertThat(read(place, "$.content[*].id")).containsExactly(9, 8, 7);
        assertThat(read(place, "$.content[*].customer.city")).containsExactly("Lyon", "Lyon", "Lyon");

        DocumentContext shipped = answer(200, "/orders", "filter[shipped]", "1");
        assertThat(read(shipped, "$.content[*].id")).containsExactly(11, 10, 8, 7, 5, 3, 2, 1);
    }

    @Test
    void someReturnsTheOrdersWithAChaiLine() throws Exception {
        DocumentContext json = answer(200, "/orders", "filter[product][some]", "Chai", "include", "details_product");

        assertThat(read(json, "$.content[*].id")).containsExactly(11, 7, 4, 1);
        assertThat(read(json, "$.content[?(@.id==4)].details[*].product")).containsExactlyInAnyOrder("Chai", "Soy Sauce");
    }

    @Test
    void noneReturnsTheOrdersWithoutAChaiLine() throws Exception {
        DocumentContext json = answer(200, "/orders", "filter[product][none]", "Chai", "include", "details_product");

        assertThat(read(json, "$.content[*].id")).containsExactly(12, 10, 9, 8, 6, 5, 3, 2);
        assertThat(read(json, "$.content[?(@.id==3)].details[*].product")).containsExactly("Aniseed Syrup");
    }

    @Test
    void everyReturnsTheOrdersWhoseLinesAllHaveMoreThanFiveItems() throws Exception {
        DocumentContext json = answer(200, "/orders", "filter[quantity][every][gt]", "5", "include", "details_product");

        assertThat(read(json, "$.content[*].id")).containsExactly(10, 7);
        assertThat(read(json, "$.content[?(@.id==7)].details[*].quantity")).containsExactlyInAnyOrder(24, 8);
        assertThat(read(json, "$.content[?(@.id==10)].details[*].product")).containsExactly("Soy Sauce");
    }

    @Test
    void twoSomeFiltersHoldOnOneLine() throws Exception {
        DocumentContext json = answer(200, "/orders", "filter[quantity][some][gt]", "5", "filter[quantity][some][lt]", "10",
                "include", "details_product");

        assertThat(read(json, "$.content[*].id")).containsExactly(7, 5, 4);
        assertThat(read(json, "$.content[?(@.id==4)].details[*].quantity")).containsExactlyInAnyOrder(3, 6);
    }
}
