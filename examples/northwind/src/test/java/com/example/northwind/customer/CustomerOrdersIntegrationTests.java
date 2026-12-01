package com.example.northwind.customer;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CustomerOrdersIntegrationTests extends AbstractApiIntegrationTests {

    private List<Map<String, Object>> customers(String include, String... more) throws Exception {
        String[] parameters = new String[more.length + 4];
        parameters[0] = "fields";
        parameters[1] = "id,company_name";
        parameters[2] = "include";
        parameters[3] = include;
        System.arraycopy(more, 0, parameters, 4, more.length);
        return answer(200, "/customers/with-orders", parameters).read("$");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> ordersOf(List<Map<String, Object>> rows, String id) {
        return (List<Map<String, Object>>) rows.stream()
                .filter(row -> row.get("id").equals(id))
                .findFirst()
                .orElseThrow()
                .get("orders");
    }

    private static double number(Map<String, Object> row, String name) {
        return ((Number) row.get(name)).doubleValue();
    }

    @Test
    void everyOrderUnderACustomerCarriesItsOwnValues() throws Exception {
        List<Map<String, Object>> rows =
                customers("orders,orders.details_count,orders.max_price", "paginate", "5");

        assertThat(rows).hasSize(5);
        List<Map<String, Object>> alfki = ordersOf(rows, "ALFKI");
        assertThat(alfki).extracting(order -> order.get("id")).containsExactly(1, 2, 11);
        assertThat(alfki).extracting(order -> order.get("details_count")).containsExactly(2, 3, 2);
        assertThat(alfki).extracting(order -> number(order, "max_price")).containsExactly(31.0, 62.5, 18.0);
        List<Map<String, Object>> bonap = ordersOf(rows, "BONAP");
        assertThat(bonap).extracting(order -> order.get("id")).containsExactly(3, 4, 12);
        assertThat(bonap).extracting(order -> order.get("details_count")).containsExactly(1, 2, 2);
        assertThat(bonap).extracting(order -> number(order, "max_price")).containsExactly(10.0, 18.0, 81.0);
    }

    @Test
    void theValuesAreTheOnesOfTheOrdinaryEndpointOfOrders() throws Exception {
        List<Map<String, Object>> expected = answer(200, "/orders/columns", "fields", "id", "include", "details_count",
                        "filter[customer]", "ERNSH", "sort", "freight")
                .read("$");

        List<Map<String, Object>> rows = customers("orders,orders.details_count", "paginate", "5");

        assertThat(ordersOf(rows, "ERNSH"))
                .extracting(order -> order.get("details_count"))
                .containsExactlyInAnyOrderElementsOf(expected.stream().map(order -> order.get("details_count")).toList());
    }

    @Test
    void aPageOfCustomersKeepsItsSizeWhateverTheNumberOfOrders() throws Exception {
        List<Map<String, Object>> rows = customers("orders,orders.details_count", "paginate", "2");

        assertThat(rows).hasSize(2);
        assertThat(rows).allSatisfy(row -> assertThat(row).containsKey("orders"));
    }

    @Test
    void theOrdersAreListedWithoutValuesWhenNoneIsAsked() throws Exception {
        List<Map<String, Object>> rows = customers("orders", "paginate", "5");

        assertThat(ordersOf(rows, "ALFKI")).extracting(order -> order.keySet().toString()).containsOnly("[id]");
        assertThat(ordersOf(rows, "ALFKI")).hasSize(3);
    }

    @Test
    void withoutIncludeThereIsNoOrdersKey() throws Exception {
        List<Map<String, Object>> rows = answer(200, "/customers/with-orders", "fields", "id,company_name").read("$");

        assertThat(rows).allSatisfy(row -> assertThat(row.keySet()).containsExactly("id", "company_name"));
    }

    @Test
    void theValuesOfOrdersThatAreNotIncludedAreIgnored() throws Exception {
        List<Map<String, Object>> rows = customers("orders.details_count");

        assertThat(rows).allSatisfy(row -> assertThat(row).doesNotContainKey("orders"));
    }

    @Test
    void anUnknownValueIsRefusedWith400AndTheNamesThatAreAllowed() throws Exception {
        DocumentContext json = answer(400, "/customers/with-orders", "fields", "id", "include", "orders.nope");

        assertThat(json.read("$.parameter", String.class)).isEqualTo("include=orders.nope");
        assertThat(json.read("$.detail", String.class))
                .isEqualTo("undeclared parameter: include=orders.nope; allowed: orders, orders.details_count, "
                        + "orders.max_price, shipped_orders");
    }

    @Test
    void theEndpointAsksForTheKeyOfTheCustomers() throws Exception {
        answer(400, "/customers/with-orders", "fields", "company_name", "include", "orders");
    }
}
