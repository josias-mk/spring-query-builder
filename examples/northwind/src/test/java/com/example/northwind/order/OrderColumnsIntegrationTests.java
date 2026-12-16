package com.example.northwind.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OrderColumnsIntegrationTests extends AbstractApiIntegrationTests {

    @Test
    void onlyTheRequestedColumnsAreReturned() throws Exception {
        List<Map<String, Object>> rows = answer(200, "/orders/columns", "fields", "id,freight").read("$");

        assertThat(rows).hasSize(12);
        assertThat(rows).allSatisfy(row -> assertThat(row.keySet()).isSubsetOf("id", "freight").contains("id"));
    }

    @Test
    void theColumnsFollowTheOrderOfTheUrl() throws Exception {
        List<Map<String, Object>> rows = answer(200, "/orders/columns", "fields", "freight,id,status", "filter[status]", "NEW")
                .read("$");

        assertThat(rows).isNotEmpty();
        assertThat(rows).allSatisfy(row -> assertThat(row.keySet()).containsExactly("freight", "id", "status"));
    }

    @Test
    void theFiltersAndTheSortApplyAndThePageIsCut() throws Exception {
        List<Integer> expected = column(answer(200, "/orders", "filter[status]", "SHIPPED", "sort", "-order_date", "paginate", "3"), "id");

        List<Integer> ids = answer(200, "/orders/columns", "fields", "id", "filter[status]", "SHIPPED", "sort", "-order_date", "paginate", "3")
                .read("$[*].id");

        assertThat(expected).hasSize(3);
        assertThat(ids).isEqualTo(expected);
    }

    @Test
    void theNewestOrderHasTheThreeRequestedColumns() throws Exception {
        List<Map<String, Object>> rows = answer(200, "/orders/columns", "fields", "id,freight,status", "sort", "-order_date", "paginate", "1")
                .read("$");

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.keySet()).containsExactly("id", "freight", "status");
            assertThat(row).containsEntry("id", 12).containsEntry("freight", 70.0).containsEntry("status", "NEW");
        });
    }

    @Test
    void theSecondPageFollowsTheFirst() throws Exception {
        List<Integer> expected = column(answer(200, "/orders", "sort", "-order_date", "paginate", "3", "page", "2"), "id");

        List<Integer> ids = answer(200, "/orders/columns", "fields", "id", "sort", "-order_date", "paginate", "3", "page", "2")
                .read("$[*].id");

        assertThat(ids).hasSize(3).isEqualTo(expected);
    }

    @Test
    void aColumnWithoutAValueIsLeftOutLikeEverywhereElseInThisApplication() throws Exception {
        List<Map<String, Object>> unshipped = answer(200, "/orders/columns", "fields", "id,shipped_date", "filter[shipped_date][null]", "true")
                .read("$");
        List<Map<String, Object>> shipped = answer(200, "/orders/columns", "fields", "id,shipped_date", "filter[shipped_date][null]", "false")
                .read("$");

        assertThat(unshipped).extracting(row -> row.get("id")).containsExactlyInAnyOrder(4, 6, 9, 12);
        assertThat(unshipped).allSatisfy(row -> assertThat(row.keySet()).containsExactly("id"));
        assertThat(shipped).hasSize(8);
        assertThat(shipped).allSatisfy(row -> assertThat(row.keySet()).containsExactly("id", "shipped_date"));
    }

    @Test
    void anUnknownColumnIsRefusedWith400AndTheNamesThatAreAllowed() throws Exception {
        DocumentContext json = answer(400, "/orders/columns", "fields", "customer");

        assertThat(json.read("$.parameter", String.class)).isEqualTo("fields=customer");
        assertThat(json.read("$.detail", String.class))
                .isEqualTo("undeclared parameter: fields=customer; allowed: freight, id, order_date, shipped_date, status");
    }

    @Test
    void withoutFieldsEveryDeclaredColumnIsRead() throws Exception {
        Map<String, Object> row = answer(200, "/orders/columns", "filter[status]", "SHIPPED", "sort", "order_date", "paginate", "1")
                .read("$[0]");

        assertThat(row.keySet()).containsExactly("id", "order_date", "shipped_date", "freight", "status");
    }

    @Test
    void withoutFieldsAComputedValueComesAfterEveryDeclaredColumn() throws Exception {
        Map<String, Object> row = answer(
                        200, "/orders/columns", "include", "details_count", "filter[status]", "SHIPPED", "sort", "order_date",
                        "paginate", "1")
                .read("$[0]");

        assertThat(row.keySet()).containsExactly("id", "order_date", "shipped_date", "freight", "status", "details_count");
    }

    @Test
    void theOrdinaryEndpointIsNotAffectedByFields() throws Exception {
        Map<String, Object> order = answer(200, "/orders", "fields", "id").read("$.content[0]");

        assertThat(order.keySet()).contains("id", "orderDate", "freight", "status");
    }

    @Test
    void theColumnsOfTheIncludedRelationComeNextToTheOnesOfTheRoot() throws Exception {
        List<Map<String, Object>> rows = answer(
                        200, "/orders/columns", "include", "customer", "fields", "id,freight",
                        "fields[customer]", "id,company_name", "sort", "-order_date", "paginate", "2")
                .read("$");

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).keySet()).containsExactly("id", "freight", "customer.id", "customer.company_name");
        assertThat(rows.get(0))
                .containsEntry("id", 12)
                .containsEntry("freight", 70.0)
                .containsEntry("customer.id", "BONAP")
                .containsEntry("customer.company_name", "Bon app'");
        assertThat(rows.get(1))
                .containsEntry("id", 11)
                .containsEntry("customer.id", "ALFKI")
                .containsEntry("customer.company_name", "Alfreds Futterkiste");
    }

    @Test
    void theColumnsOfTheRelationEqualTheOnesOfTheOrdinaryEndpoint() throws Exception {
        List<String> expected = answer(200, "/orders", "include", "customer", "sort", "-order_date", "paginate", "5")
                .read("$.content[*].customer.companyName");

        List<String> names = answer(
                        200, "/orders/columns", "include", "customer", "fields", "id",
                        "fields[customer]", "company_name", "sort", "-order_date", "paginate", "5")
                .read("$[*]['customer.company_name']");

        assertThat(expected).hasSize(5);
        assertThat(names).isEqualTo(expected);
    }

    @Test
    void theColumnsOfARelationThatIsNotIncludedAreLeftOut() throws Exception {
        List<Map<String, Object>> rows = answer(200, "/orders/columns", "fields", "id", "fields[customer]", "id,company_name")
                .read("$");

        assertThat(rows).allSatisfy(row -> assertThat(row.keySet()).containsExactly("id"));
    }

    @Test
    void anUnknownColumnOfTheRelationIsRefusedWith400AndTheNamesThatAreAllowed() throws Exception {
        DocumentContext json = answer(400, "/orders/columns", "include", "customer", "fields[customer]", "garbage");

        assertThat(json.read("$.parameter", String.class)).isEqualTo("fields[customer]=garbage");
        assertThat(json.read("$.detail", String.class))
                .isEqualTo("undeclared parameter: fields[customer]=garbage; allowed: company_name, id");
    }

    @Test
    void aRelationWithoutColumnsDeclaredIsRefusedWith400() throws Exception {
        DocumentContext json = answer(400, "/orders/columns", "include", "details", "fields[details]", "quantity");

        assertThat(json.read("$.parameter", String.class)).isEqualTo("fields[details]");
        assertThat(json.read("$.detail", String.class)).isEqualTo("undeclared parameter: fields[details]; allowed: customer");
    }

    @Test
    void aComputedValueComesNextToTheColumns() throws Exception {
        List<Map<String, Object>> rows = answer(
                        200, "/orders/columns", "fields", "id,freight", "include", "details_count,quantity_total", "sort", "freight")
                .read("$");

        assertThat(rows).hasSize(12);
        assertThat(rows).allSatisfy(row -> assertThat(row.keySet())
                .contains("id", "details_count", "quantity_total")
                .isSubsetOf("id", "freight", "details_count", "quantity_total"));
    }

    @Test
    void theValuesOfTheFirstOrdersAreTheOnesOfTheirLines() throws Exception {
        List<Map<String, Object>> rows = answer(
                        200, "/orders/columns", "fields", "id", "include", "details_count,quantity_total", "sort", "order_date")
                .read("$");

        assertThat(rows.get(0)).containsEntry("id", 1).containsEntry("details_count", 2).containsEntry("quantity_total", 14);
        assertThat(rows.get(1)).containsEntry("id", 2).containsEntry("details_count", 3).containsEntry("quantity_total", 31);
        assertThat(rows.get(2)).containsEntry("id", 3).containsEntry("details_count", 1).containsEntry("quantity_total", 5);
    }

    @Test
    void theValuesFollowTheFiltersAndThePage() throws Exception {
        List<Map<String, Object>> rows = answer(
                        200, "/orders/columns", "fields", "id", "include", "details_count", "filter[status]", "SHIPPED",
                        "sort", "-order_date", "paginate", "3")
                .read("$");

        List<Integer> ids = answer(200, "/orders", "filter[status]", "SHIPPED", "sort", "-order_date", "paginate", "3")
                .read("$.content[*].id");
        assertThat(rows).hasSize(3);
        assertThat(rows).extracting(row -> row.get("id")).isEqualTo(ids);
        assertThat(rows).allSatisfy(row -> assertThat(row).containsKey("details_count"));
    }

    @Test
    void aValueAskedWithoutItsRelationLoadsNoRelation() throws Exception {
        List<Map<String, Object>> rows = answer(200, "/orders/columns", "fields", "id", "include", "details_count").read("$");

        assertThat(rows).allSatisfy(row -> assertThat(row.keySet()).containsExactly("id", "details_count"));
    }

    @Test
    void anUnknownIncludeIsRefusedWith400AndTheValuesAreInTheNamesThatAreAllowed() throws Exception {
        DocumentContext json = answer(400, "/orders/columns", "fields", "id", "include", "details_total");

        assertThat(json.read("$.parameter", String.class)).isEqualTo("include=details_total");
        assertThat(json.read("$.detail", String.class))
                .isEqualTo("undeclared parameter: include=details_total; allowed: customer, details, details_count, "
                        + "details_product, employee, quantity_total");
    }
}
