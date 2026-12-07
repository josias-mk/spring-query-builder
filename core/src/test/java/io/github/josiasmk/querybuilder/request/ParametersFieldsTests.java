package io.github.josiasmk.querybuilder.request;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ParametersFieldsTests {

    private static Parameters of(String key, String... values) {
        Map<String, List<String>> raw = new HashMap<>();
        raw.put(key, Arrays.asList(values));
        return Parameters.of(raw);
    }

    @Test
    void fieldsAreReadLikeSortAndInclude() {
        assertThat(of("fields", "id,freight").fields()).containsExactly("id", "freight");
        assertThat(of("sort", "-id,freight").sorts()).containsExactly("-id", "freight");
        assertThat(of("include", "customer,details").includes()).containsExactly("customer", "details");
    }

    @Test
    void anEmptyOrMissingValueGivesNoField() {
        assertThat(of("fields", "").fields()).isEmpty();
        assertThat(of("fields").fields()).isEmpty();
        assertThat(of("fields", (String) null).fields()).isEmpty();
    }

    @Test
    void aParameterThatIsNotFieldsIsNotRead() {
        assertThat(of("field", "id").fields()).isEmpty();
        assertThat(of("fields[orders]", "id").fields()).isEmpty();
        assertThat(of("Fields", "id").fields()).isEmpty();
    }

    @Test
    void aNullValueDoesNotBreakSortAndInclude() {
        assertThat(of("sort", (String) null).sorts()).isEmpty();
        assertThat(of("include", (String) null).includes()).isEmpty();
    }

    @Test
    void theFieldsOfARelationAreReadByRelation() {
        Map<String, List<String>> raw = new java.util.LinkedHashMap<>();
        raw.put("fields[customer]", List.of("id,company_name"));
        raw.put("fields[employee]", List.of("last_name"));
        raw.put("fields", List.of("freight"));
        Parameters parameters = Parameters.of(raw);

        assertThat(parameters.relationFields())
                .containsOnlyKeys("customer", "employee")
                .containsEntry("customer", List.of("id", "company_name"))
                .containsEntry("employee", List.of("last_name"));
        assertThat(parameters.fields()).containsExactly("freight");
    }

    @Test
    void aMalformedRelationKeyIsNotRead() {
        assertThat(of("fields[]", "id").relationFields()).isEmpty();
        assertThat(of("fields[customer][x]", "id").relationFields()).isEmpty();
        assertThat(of("fields[customer", "id").relationFields()).isEmpty();
        assertThat(of("fields[customer]x", "id").relationFields()).isEmpty();
    }

    @Test
    void anEmptyOrNullValueForARelationGivesNoField() {
        assertThat(of("fields[customer]", "").relationFields().get("customer")).isEmpty();
        assertThat(of("fields[customer]", (String) null).relationFields().get("customer")).isEmpty();
        assertThat(of("fields[customer]").relationFields()).isEmpty();
    }
}
