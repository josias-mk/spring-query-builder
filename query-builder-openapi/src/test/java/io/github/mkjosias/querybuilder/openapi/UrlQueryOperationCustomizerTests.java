package io.github.mkjosias.querybuilder.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.Description;
import io.github.mkjosias.querybuilder.filter.FilterDescription;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UrlQueryOperationCustomizerTests {

    private static List<String> names(List<Parameter> parameters) {
        return parameters.stream().map(Parameter::getName).toList();
    }

    private static List<Object> allowed(Parameter parameter) {
        return List.<Object>copyOf(((ArraySchema) parameter.getSchema()).getItems().getEnum());
    }

    private static Parameter named(List<Parameter> parameters, String name) {
        return parameters.stream().filter(parameter -> parameter.getName().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void aFilterThroughAToManyRelationIsDescribedByTheThreeWords() {
        Description description = new Description(
                List.of(new FilterDescription("product", List.of("contains", "eq"), true)),
                List.of(), List.of(), List.of(), List.of(), Map.of());

        assertThat(names(UrlQueryOperationCustomizer.parametersOf(description)))
                .containsExactly("filter[product][some]", "filter[product][none]", "filter[product][every]");
    }

    @Test
    void aFilterWithoutComparisonsIsOneParameter() {
        Description description = new Description(
                List.of(new FilterDescription("search", List.of(), false)),
                List.of(), List.of(), List.of(), List.of(), Map.of());

        assertThat(names(UrlQueryOperationCustomizer.parametersOf(description))).containsExactly("filter[search]");
    }

    @Test
    void equalityHasNoBracketsAndTheOtherComparisonsDo() {
        Description description = new Description(
                List.of(new FilterDescription("freight", List.of("eq", "gt"), false)),
                List.of(), List.of(), List.of(), List.of(), Map.of());

        assertThat(names(UrlQueryOperationCustomizer.parametersOf(description))).containsExactly("filter[freight]", "filter[freight][gt]");
    }

    @Test
    void aSortListsTheNamesAndTheirDescendingForm() {
        Description description = new Description(
                List.of(), List.of("order_date", "freight"), List.of("-order_date"), List.of(), List.of(), Map.of());

        Parameter sort = named(UrlQueryOperationCustomizer.parametersOf(description), "sort");

        assertThat(allowed(sort)).containsExactly("order_date", "freight", "-order_date", "-freight");
        assertThat(sort.getDescription()).contains("Default: -order_date.");
    }

    @Test
    void includesFieldsAndTheFieldsOfARelationAreListParameters() {
        Description description = new Description(
                List.of(), List.of(), List.of(), List.of("customer", "details_count"), List.of("id", "status"),
                Map.of("customer", List.of("company_name")));

        List<Parameter> parameters = UrlQueryOperationCustomizer.parametersOf(description);

        assertThat(names(parameters)).containsExactly("include", "fields", "fields[customer]");
        assertThat(allowed(named(parameters, "fields[customer]"))).containsExactly("company_name");
    }

    @Test
    void nothingDeclaredDescribesNothing() {
        assertThat(UrlQueryOperationCustomizer.parametersOf(new Description(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of())))
                .isEmpty();
    }
}
