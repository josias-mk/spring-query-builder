package io.github.josiasmk.querybuilder.jpa.criteria;
import io.github.josiasmk.querybuilder.jpa.Translator;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.employee.Employee;
import io.github.josiasmk.querybuilder.jpa.utils.Database;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.josiasmk.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.junit.jupiter.api.Test;

class RelationFilterTests extends IntegrationTestBase {

    @Test
    void filtersOnAPropertyOfAnEmbeddedValueOfTheRelation() {
        assertThat(orderIds("filter[country]", "France")).containsExactlyInAnyOrder(3, 4, 7, 8, 9, 12);
        assertThat(orderIds("filter[country]", "Germany")).containsExactlyInAnyOrder(1, 2, 11);
    }

    @Test
    void anEmbeddedValueOfTheRelationAddsNoJoinOfItsOwn() {
        assertThat(orderIds("filter[country]", "France")).containsExactlyInAnyOrder(3, 4, 7, 8, 9, 12);

        String sql = Database.sql().get(0).toLowerCase();
        assertThat(sql.split(" join ", -1)).hasSize(2);
        assertThat(sql).contains("join customers").doesNotContain("address");
    }

    @Test
    void anEmbeddedValueOfTheRootAddsNoJoin() {
        assertThat(customerIds("filter[country]", "France", "filter[city]", "Lyon")).containsExactly("FRUIT");

        String sql = Database.sql().get(0).toLowerCase();
        assertThat(sql).doesNotContain(" join ").doesNotContain("address");
    }

    @Test
    void filtersOnARelationWhoseRowsMayBeMissing() {
        assertThat(orderIds("filter[employee]", "Suyama")).containsExactlyInAnyOrder(1, 3, 12);
        assertThat(orderIds("filter[employee]", "King")).containsExactlyInAnyOrder(2, 5, 9);
    }

    @Test
    void filtersTwoLevelsDeepThroughASelfReference() {
        assertThat(orderIds("filter[manager]", "Fuller")).containsExactlyInAnyOrder(4, 7, 8, 10, 11);
    }

    @Test
    void filtersThreeLevelsDeepThroughASelfReference() {
        assertThat(orderIds("filter[senior]", "Fuller")).containsExactlyInAnyOrder(1, 2, 3, 5, 9, 12);
    }

    @Test
    void filtersOnAnotherRelation() {
        assertThat(orderIds("filter[shipper]", "United Package")).containsExactlyInAnyOrder(2, 4, 7, 9, 11);
    }

    @Test
    void twoFiltersOnTheSameRelationShareOneJoin() {
        List<Integer> result = orderIds("filter[country]", "France", "filter[company]", "fruit");

        assertThat(result).containsExactlyInAnyOrder(7, 8, 9);
        assertThat(Database.sql().get(0).split("join customers", -1)).hasSize(2);
    }

    @Test
    void aFilterThroughAListKeepsTheOrdersThatHoldTheValue() {
        assertThat(orderIds("filter[product][some]", "Chai")).containsExactlyInAnyOrder(1, 4, 7, 11);
    }

    @Test
    void aFilterThroughAListReturnsEachOrderOnce() {
        assertThat(orderIds("filter[category][some]", "Seafood")).containsExactlyInAnyOrder(1, 2, 5, 8, 9, 12);
    }

    @Test
    void aFilterThroughAManyToManyReturnsEachCustomerOnce() {
        assertThat(customerIds("filter[demographic][some]", "RETAIL,WHOLE")).containsExactlyInAnyOrder("ALFKI", "BONAP", "ERNSH", "FRUIT");
    }

    @Test
    void aFilterThroughAManyToManyReturnsEachEmployeeOnce() {
        var query = read(Queries.EMPLOYEES, "filter[territory][some]", "Boston,New York");

        List<Integer> ids = repository(Employee.class).findAll(Translator.of(query).filters(), Translator.of(query).sort()).stream()
                .map(Employee::getId)
                .toList();

        assertThat(ids).containsExactlyInAnyOrder(1, 2, 5);
    }
}
