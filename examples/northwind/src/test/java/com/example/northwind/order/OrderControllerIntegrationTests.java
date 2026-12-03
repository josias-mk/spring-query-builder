package com.example.northwind.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OrderControllerIntegrationTests extends AbstractApiIntegrationTests {

    private List<Integer> ids(DocumentContext json) {
        return column(json, "id");
    }

    @Test
    void shippedOrdersNewestFirstWithTheirCustomerAndTheTotal() throws Exception {
        DocumentContext json = answer(200, "/orders",
                "filter[status]", "SHIPPED", "include", "customer", "sort", "-order_date", "paginate", "3", "page", "2");

        assertThat(ids(json)).containsExactly(7, 5, 3);
        assertThat(number(json, "totalElements")).isEqualTo(8);
        assertThat(json.read("$.content[0].customer.companyName", String.class)).isEqualTo("100% Fruit_Market");
    }

    @Test
    void aListRelationIsLoadedForTheRowsOfThePage() throws Exception {
        DocumentContext json = answer(200, "/orders", "include", "details", "sort", "order_date");

        List<Integer> quantities = json.read("$.content[?(@.id==2)].details[*].quantity");
        assertThat(quantities).containsExactlyInAnyOrder(10, 20, 1);
        assertThat(number(json, "totalElements")).isEqualTo(12);
    }

    @Test
    void aRelationNobodyAskedForIsNotLoaded() throws Exception {
        DocumentContext json = answer(200, "/orders/2");
        Map<String, Object> body = json.read("$");

        assertThat(body.get("id")).isEqualTo(2);
        assertThat(body).doesNotContainKeys("customer", "details");
    }

    @Test
    void severalValuesOfAFilterAreAnIn() throws Exception {
        DocumentContext json = answer(200, "/orders", "filter[customer]", "ALFKI;BONAP");

        assertThat(ids(json)).containsExactlyInAnyOrder(1, 2, 3, 4, 11, 12);
        assertThat(number(json, "totalElements")).isEqualTo(6);
    }

    @Test
    void aFilterCanGoThroughARelation() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[country]", "France"))).containsExactlyInAnyOrder(3, 4, 7, 8, 9, 12);
    }

    @Test
    void theClientChoosesTheComparisonInTheUrl() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[freight][gt]", "30"))).containsExactlyInAnyOrder(2, 5, 8, 10, 12);
        assertThat(ids(answer(200, "/orders", "filter[order_date][gte]", "2026-06-01"))).containsExactlyInAnyOrder(10, 11, 12);
        assertThat(ids(answer(200, "/orders", "filter[order_date][between]", "2026-02-01,2026-03-31")))
                .containsExactlyInAnyOrder(2, 3, 4, 5);
    }

    @Test
    void aComparisonNotDeclaredForTheFieldIsRefusedWith400() throws Exception {
        assertThat(answer(400, "/orders", "filter[freight][lt]", "5").read("$.parameter", String.class))
                .isEqualTo("filter[freight][lt]");
        assertThat(answer(400, "/orders", "filter[order_date][contains]", "2026").read("$.parameter", String.class))
                .isEqualTo("filter[order_date][contains]");
    }

    @Test
    void nullTrueFindsTheEmptyAndNullFalseTheOthers() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[shipped_date][null]", "true"))).containsExactlyInAnyOrder(4, 6, 9, 12);
        assertThat(ids(answer(200, "/orders", "filter[shipped_date][null]", "false")))
                .containsExactlyInAnyOrder(1, 2, 3, 5, 7, 8, 10, 11);
    }

    @Test
    void aTextComparisonGoesThroughARelation() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[city][starts]", "Ly"))).containsExactlyInAnyOrder(7, 8, 9);
    }

    @Test
    void aSearchReadsSeveralFieldsWithOr() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[search]", "ha"))).containsExactlyInAnyOrder(5, 6, 8, 10, 11);
    }

    @Test
    void aHibernateFilterOfTheEntityIsDrivenByTheUrlAndStopsWithTheRequest() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[min_freight]", "20")))
                .containsExactlyInAnyOrder(1, 2, 5, 7, 8, 10, 12);
        assertThat(ids(answer(200, "/orders"))).hasSize(12);
        assertThat(answer(422, "/orders", "filter[min_freight]", "much").read("$.parameter", String.class))
                .isEqualTo("filter.min_freight");
        answer(404, "/orders/3", "filter[min_freight]", "20");
        assertThat(answer(200, "/orders/columns", "fields", "id", "filter[min_freight]", "60", "sort", "freight")
                        .<List<Integer>>read("$[*].id"))
                .containsExactly(2, 12, 5);
    }

    @Test
    void aQueryOfTheApplicationIsAFilter() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[place]", "France:Lyon"))).containsExactlyInAnyOrder(7, 8, 9);
        assertThat(answer(422, "/orders", "filter[place]", "Lyon").read("$.parameter", String.class)).isEqualTo("filter.place");
    }

    @Test
    void aSpecificationIsAFilter() throws Exception {
        assertThat(ids(answer(200, "/orders", "filter[shipped]", "1"))).containsExactlyInAnyOrder(1, 2, 3, 5, 7, 8, 10, 11);
    }

    @Test
    void aNestedRelationIsLoadedWithItsList() throws Exception {
        DocumentContext json = answer(200, "/orders", "include", "details_product", "sort", "order_date");

        List<Integer> quantities = json.read("$.content[?(@.id==2)].details[*].quantity");
        assertThat(quantities).containsExactlyInAnyOrder(10, 20, 1);
        assertThat(number(json, "totalElements")).isEqualTo(12);
    }

    @Test
    void anUnknownFilterIsRefusedWith400() throws Exception {
        DocumentContext json = answer(400, "/orders", "filter[debtor]", "57");

        assertThat(json.read("$.parameter", String.class)).isEqualTo("filter[debtor]");
        assertThat(json.read("$.status", Integer.class)).isEqualTo(400);
        assertThat(json.read("$.detail", String.class)).isEqualTo(
                "undeclared parameter: filter[debtor]; allowed: city, country, customer, freight, min_freight, order_date, place, search, shipped, shipped_date, status");
    }

    @Test
    void anUndeclaredRelationAndAnUndeclaredSortAreRefusedWith400() throws Exception {
        assertThat(answer(400, "/orders", "include", "media").read("$.parameter", String.class)).isEqualTo("include=media");
        assertThat(answer(400, "/orders", "sort", "created_at").read("$.parameter", String.class)).isEqualTo("sort=created_at");
    }

    @Test
    void anUnreadableValueIsRefusedWith422() throws Exception {
        assertThat(answer(422, "/orders", "filter[order_date][gte]", "yesterday").read("$.parameter", String.class))
                .isEqualTo("filter.order_date");
        assertThat(answer(422, "/orders", "filter[status]", "LOST").read("$.parameter", String.class))
                .isEqualTo("filter.status");
    }

    @Test
    void thePageSizeIsLimitedTo50() throws Exception {
        assertThat(number(answer(200, "/orders", "paginate", "500"), "size")).isEqualTo(50);
    }

    @Test
    void oneOrderWithItsCustomer() throws Exception {
        DocumentContext json = answer(200, "/orders/2", "include", "customer");

        assertThat(json.read("$.id", Integer.class)).isEqualTo(2);
        assertThat(json.read("$.customer.companyName", String.class)).isEqualTo("Alfreds Futterkiste");
    }

    @Test
    void aMissingOrderIs404() throws Exception {
        answer(404, "/orders/99");
    }
}
