package com.example.northwind.customer;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import org.junit.jupiter.api.Test;

class CustomerControllerIntegrationTests extends AbstractApiIntegrationTests {

    @Test
    void customersAreSortedByCompanyByDefault() throws Exception {
        DocumentContext json = answer(200, "/customers");

        assertThat(CustomerControllerIntegrationTests.<String>column(json, "id"))
                .containsExactly("FRUIT", "ALFKI", "BONAP", "ERNSH", "HANAR");
    }

    @Test
    void aFilterCanSelectTheCountry() throws Exception {
        DocumentContext json = answer(200, "/customers", "filter[country]", "France");

        assertThat(CustomerControllerIntegrationTests.<String>column(json, "id")).containsExactly("FRUIT", "BONAP");
    }

    @Test
    void aTextFilterFindsPartOfTheCompanyName() throws Exception {
        DocumentContext json = answer(200, "/customers", "filter[search]", "Handel");

        assertThat(CustomerControllerIntegrationTests.<String>column(json, "id")).containsExactly("ERNSH");
    }

    @Test
    void aSearchReadsTheCompanyAndTheContactWithOr() throws Exception {
        DocumentContext json = answer(200, "/customers", "filter[search]", "mar");

        assertThat(CustomerControllerIntegrationTests.<String>column(json, "id")).containsExactly("FRUIT", "ALFKI", "HANAR");
    }

    @Test
    void aSortOfTheApplicationOrdersByAnExpressionAndKeepsTheTotal() throws Exception {
        DocumentContext json = answer(200, "/customers", "sort", "-name_length", "paginate", "3");

        assertThat(CustomerControllerIntegrationTests.<String>column(json, "id")).containsExactly("ALFKI", "FRUIT", "HANAR");
        assertThat(number(json, "totalElements")).isEqualTo(5);
    }

    @Test
    void aRelationRestrictedInTheEntityLoadsOnlyItsRows() throws Exception {
        DocumentContext json = answer(200, "/customers", "include", "shipped_orders", "paginate", "3");

        List<Integer> fruit = json.read("$.content[?(@.id=='FRUIT')].shippedOrders[*].id");
        List<Integer> bonap = json.read("$.content[?(@.id=='BONAP')].shippedOrders[*].id");
        assertThat(CustomerControllerIntegrationTests.<String>column(json, "id")).containsExactly("FRUIT", "ALFKI", "BONAP");
        assertThat(fruit).containsExactlyInAnyOrder(7, 8);
        assertThat(bonap).containsExactly(3);
        assertThat(number(json, "totalElements")).isEqualTo(5);
    }

    @Test
    void theOrdersOfEachCustomerOfThePageAreLoadedOnRequest() throws Exception {
        DocumentContext json = answer(200, "/customers", "filter[country]", "Brazil", "include", "orders");

        List<Integer> orders = json.read("$.content[0].orders[*].id");
        assertThat(orders).containsExactly(10);
    }

    @Test
    void oneCustomerWithItsOrders() throws Exception {
        DocumentContext json = answer(200, "/customers/BONAP", "include", "orders");

        List<Integer> orders = json.read("$.orders[*].id");
        assertThat(json.read("$.companyName", String.class)).isEqualTo("Bon app'");
        assertThat(orders).containsExactlyInAnyOrder(3, 4, 12);
    }

    @Test
    void anUnknownFilterIsRefusedWith400() throws Exception {
        assertThat(answer(400, "/customers", "filter[debtor]", "57").read("$.parameter", String.class))
                .isEqualTo("filter[debtor]");
    }

    @Test
    void aMissingCustomerIs404() throws Exception {
        answer(404, "/customers/NOBODY");
    }
}
