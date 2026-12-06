package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;

class IncludeSingleTests extends IntegrationTestBase {

    private List<Order> found(String... keysAndValues) {
        ParsedQuery<Order> query = order(keysAndValues);
        return orders.findAll(Translator.of(query).filters(), Translator.of(query).sort());
    }

    @Test
    void withoutIncludeTheRelationsStayLazy() {
        List<Order> result = found();

        assertThat(result).hasSize(12);
        assertThat(result).noneMatch(order -> Hibernate.isInitialized(order.getCustomer()));
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void includeLoadsSeveralRelationsInTheSameQuery() {
        List<Order> result = found("include", "customer,employee,shipper");

        assertThat(result).hasSize(12);
        assertThat(result).allMatch(order -> Hibernate.isInitialized(order.getCustomer()));
        assertThat(result).allMatch(order -> Hibernate.isInitialized(order.getEmployee()));
        assertThat(result).allMatch(order -> Hibernate.isInitialized(order.getShipper()));
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void aMissingRelationKeepsTheRow() {
        List<Order> result = found("include", "employee,shipper");

        Order withoutEmployee = result.stream().filter(order -> order.getId() == 6).findFirst().orElseThrow();
        assertThat(withoutEmployee.getEmployee()).isNull();
        assertThat(withoutEmployee.getShipper()).isNull();
        assertThat(result).hasSize(12);
    }

    @Test
    void onlyTheRequestedRelationIsLoaded() {
        List<Order> result = found("include", "employee");

        assertThat(result).allMatch(order -> Hibernate.isInitialized(order.getEmployee()));
        assertThat(result).noneMatch(order -> Hibernate.isInitialized(order.getCustomer()));
    }

    @Test
    void includeAndFilterOnTheSameRelationGiveTheRightRows() {
        List<Order> result = found("include", "customer", "filter[customer]", "ALFKI");

        assertThat(orderIdsOf(result)).containsExactlyInAnyOrder(1, 2, 11);
        assertThat(result).allMatch(order -> Hibernate.isInitialized(order.getCustomer()));
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void aSelfReferenceIsLoadedLikeAnyOtherRelation() {
        ParsedQuery<Employee> query = read(Queries.EMPLOYEES, "include", "manager");

        List<Employee> result = repository(Employee.class).findAll(Translator.of(query).filters(), Translator.of(query).sort());

        assertThat(result).hasSize(5);
        assertThat(result).allMatch(employee -> Hibernate.isInitialized(employee.getManager()));
        assertThat(result).filteredOn(employee -> employee.getId() == 5).singleElement()
                .satisfies(employee -> assertThat(employee.getManager().getLastName()).isEqualTo("Fuller"));
        assertThat(result).filteredOn(employee -> employee.getId() == 1).singleElement()
                .satisfies(employee -> assertThat(employee.getManager()).isNull());
        assertThat(Database.statements()).isEqualTo(1);
    }
}
