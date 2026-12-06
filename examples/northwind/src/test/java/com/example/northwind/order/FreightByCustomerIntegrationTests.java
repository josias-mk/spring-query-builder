package com.example.northwind.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class FreightByCustomerIntegrationTests extends AbstractApiIntegrationTests {

    @Test
    void theTotalsOnlyCountTheOrdersTheUrlSelects() throws Exception {
        Map<String, BigDecimal> totals = totals(answer(200, "/orders/freight-by-customer", "filter[status]", "SHIPPED"));

        assertThat(totals).containsOnlyKeys("ALFKI", "BONAP", "ERNSH", "FRUIT", "HANAR");
        assertThat(totals.get("ALFKI")).isEqualByComparingTo("95.48");
        assertThat(totals.get("BONAP")).isEqualByComparingTo("12.50");
        assertThat(totals.get("ERNSH")).isEqualByComparingTo("140.00");
        assertThat(totals.get("FRUIT")).isEqualByComparingTo("67.30");
        assertThat(totals.get("HANAR")).isEqualByComparingTo("33.10");
    }

    @Test
    void withoutFilterTheTotalsCountEveryOrder() throws Exception {
        Map<String, BigDecimal> totals = totals(answer(200, "/orders/freight-by-customer"));

        assertThat(totals).containsOnlyKeys("ALFKI", "BONAP", "ERNSH", "FRUIT", "HANAR");
        assertThat(totals.get("ALFKI")).isEqualByComparingTo("95.48");
        assertThat(totals.get("BONAP")).isEqualByComparingTo("91.25");
        assertThat(totals.get("ERNSH")).isEqualByComparingTo("140.00");
        assertThat(totals.get("FRUIT")).isEqualByComparingTo("87.29");
        assertThat(totals.get("HANAR")).isEqualByComparingTo("33.10");
    }

    @Test
    void anUndeclaredFilterIsRefusedWith400() throws Exception {
        DocumentContext json = answer(400, "/orders/freight-by-customer", "filter[debtor]", "1");

        assertThat(json.read("$.parameter", String.class)).isEqualTo("filter[debtor]");
    }

    private static Map<String, BigDecimal> totals(DocumentContext json) {
        Map<String, Object> raw = json.read("$");
        Map<String, BigDecimal> totals = new TreeMap<>();
        raw.forEach((customer, total) -> totals.put(customer, new BigDecimal(total.toString())));
        return totals;
    }
}
