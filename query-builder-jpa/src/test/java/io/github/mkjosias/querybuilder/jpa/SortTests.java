package io.github.mkjosias.querybuilder.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.employee.Employee;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import org.junit.jupiter.api.Test;

class SortTests extends IntegrationTestBase {

    @Test
    void theDefaultSortApplies() {
        assertThat(orderIds()).containsExactly(12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
    }

    @Test
    void anAscendingSortOnAValue() {
        assertThat(orderIds("filter[freight_min]", "0", "sort", "freight")).containsExactly(11, 4, 3, 9, 7, 1, 10, 8, 2, 12, 5);
    }

    @Test
    void aDescendingSortOnAValue() {
        assertThat(orderIds("filter[freight_min]", "0", "sort", "-freight")).containsExactly(5, 12, 2, 8, 10, 1, 7, 9, 3, 4, 11);
    }

    @Test
    void severalKeysKeepTheRequestedOrderOfKeys() {
        assertThat(orderIds("sort", "company,order_date")).containsExactly(7, 8, 9, 1, 2, 11, 3, 4, 12, 5, 6, 10);
    }

    @Test
    void aFilterAndASortAreAppliedTogether() {
        assertThat(orderIds("filter[customer]", "FRUIT", "sort", "-order_date")).containsExactly(9, 8, 7);
    }

    @Test
    void theDefaultSortOfAnotherDeclaration() {
        var query = read(Queries.EMPLOYEES);

        assertThat(repository(Employee.class).findAll(query.where(), query.sort()).stream().map(Employee::getId))
                .containsExactly(2, 5, 1, 4, 3);
    }
}
