package com.example.northwind.employee;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import org.junit.jupiter.api.Test;

class EmployeeControllerIntegrationTests extends AbstractApiIntegrationTests {

    private List<Integer> ids(DocumentContext json) {
        return column(json, "id");
    }

    @Test
    void employeesAreSortedByLastNameByDefault() throws Exception {
        assertThat(ids(answer(200, "/employees"))).containsExactly(2, 5, 1, 4, 3);
    }

    @Test
    void aFilterCanGoThroughTheManager() throws Exception {
        assertThat(ids(answer(200, "/employees", "filter[manager]", "Buchanan"))).containsExactly(4, 3);
    }

    @Test
    void aFilterCanGoThroughAList() throws Exception {
        assertThat(ids(answer(200, "/employees", "filter[territory][some]", "Portland"))).containsExactly(5, 4);
    }

    @Test
    void aCallbackFilterFindsTheEmployeesWithoutManager() throws Exception {
        assertThat(ids(answer(200, "/employees", "filter[no_manager]", "true"))).containsExactly(1);
    }

    @Test
    void theManagerAndTheListsAreLoadedOnRequest() throws Exception {
        DocumentContext json = answer(200, "/employees/2", "include", "subordinates,territories");

        List<String> subordinates = json.read("$.subordinates[*].lastName");
        List<String> territories = json.read("$.territories[*]");
        assertThat(subordinates).containsExactlyInAnyOrder("Suyama", "King");
        assertThat(territories).containsExactlyInAnyOrder("Boston", "New York");
    }

    @Test
    void oneEmployeeWithItsManager() throws Exception {
        DocumentContext json = answer(200, "/employees/3", "include", "manager");

        assertThat(json.read("$.manager.lastName", String.class)).isEqualTo("Buchanan");
    }

    @Test
    void aMissingEmployeeIs404() throws Exception {
        answer(404, "/employees/99");
    }
}
