package com.example.northwind;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OpenApiIntegrationTests extends AbstractApiIntegrationTests {

    private static final String ORDERS = "$.paths['/orders'].get.parameters";

    private List<String> parameterNames(DocumentContext json) {
        return json.read(ORDERS + "[*].name");
    }

    private List<String> allowedValues(DocumentContext json, String parameter) {
        List<List<String>> found = json.read(ORDERS + "[?(@.name=='" + parameter + "')].schema.items.enum");
        return found.get(0);
    }

    @Test
    void theOrdersRouteIsDescribedByWhatItsDeclarationAllows() throws Exception {
        DocumentContext json = answer(200, "/v3/api-docs");

        assertThat(parameterNames(json))
                .contains("filter[status]", "filter[status][ne]", "filter[freight][gt]", "filter[order_date][between]", "sort", "include");
        assertThat(allowedValues(json, "sort")).contains("order_date", "-order_date");
        assertThat(allowedValues(json, "include")).contains("customer", "details");
    }

    @Test
    void aComparisonThatTheTypeRefusesIsNotDescribed() throws Exception {
        DocumentContext json = answer(200, "/v3/api-docs");

        assertThat(parameterNames(json)).doesNotContain("filter[status][gt]", "filter[city][gt]", "filter[freight][lt]");
    }

    @Test
    void theReadQueryItselfIsNotAParameterOfTheApi() throws Exception {
        DocumentContext json = answer(200, "/v3/api-docs");

        assertThat(parameterNames(json)).doesNotContain("query");
        Map<String, Object> schemas = json.read("$.components.schemas");
        assertThat(schemas).doesNotContainKeys("ParsedQueryOrder", "Comparison", "Operator");
    }

    @Test
    void theColumnsRouteDescribesFieldsAndTheColumnsOfARelation() throws Exception {
        DocumentContext json = answer(200, "/v3/api-docs");

        List<String> names = json.read("$.paths['/orders/columns'].get.parameters[*].name");
        assertThat(names).contains("fields", "fields[customer]", "include");
    }
}
