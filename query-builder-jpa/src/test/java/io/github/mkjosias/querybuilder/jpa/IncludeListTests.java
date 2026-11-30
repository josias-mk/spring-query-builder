package io.github.mkjosias.querybuilder.jpa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.customer.Customer;
import com.example.northwind.customer.CustomerDemographic;
import com.example.northwind.employee.Employee;
import com.example.northwind.employee.Territory;
import com.example.northwind.order.Order;
import com.example.northwind.product.Category;
import com.example.northwind.product.Product;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.hibernate.Hibernate;
import org.hibernate.loader.MultipleBagFetchException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class IncludeListTests extends IntegrationTestBase {

    private <T> Page<T> page(JpaUrlQuery<T> declaration, Class<T> type, int size, String... keysAndValues) {
        JpaParsedQuery<T> query = read(declaration, keysAndValues);
        return repository(type).findAll(query.where(), PageRequest.of(0, size, query.sort()));
    }

    @Test
    void aListIsLoadedWithTheRowsOfThePageInOneQuery() {
        Page<Order> page = orderPage(0, 4, "include", "details", "sort", "order_date");

        assertThat(orderIdsOf(page.getContent())).containsExactly(1, 2, 3, 4);
        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).allMatch(order -> Hibernate.isInitialized(order.getDetails()));
        assertThat(page.getContent()).extracting(order -> order.getDetails().size()).containsExactly(2, 3, 1, 2);
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void theLimitOfThePageAppliesToTheRowsNotToTheJoinedLines() {
        Page<Order> page = orderPage(0, 4, "include", "details", "sort", "order_date");

        assertThat(Database.sql()).filteredOn(sql -> !sql.contains("count(")).singleElement()
                .satisfies(sql -> assertThat(sql.toLowerCase()).containsAnyOf("fetch first", " limit "));
        assertThat(page.getContent()).hasSize(4);
    }

    @Test
    void aListOfARowWithATextKey() {
        Page<Customer> page = page(Queries.CUSTOMERS, Customer.class, 3, "include", "orders");

        assertThat(page.getContent()).extracting(Customer::getId).containsExactly("FRUIT", "ALFKI", "BONAP");
        assertThat(page.getContent()).extracting(customer -> customer.getOrders().stream().map(Order::getId).sorted().toList())
                .containsExactly(List.of(7, 8, 9), List.of(1, 2, 11), List.of(3, 4, 12));
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void aSelfReferenceAndAManyToManyAreLoadedByTheSameQuery() {
        Page<Employee> page = page(Queries.EMPLOYEES, Employee.class, 3, "include", "subordinates,territories");

        assertThat(page.getContent()).extracting(Employee::getLastName).containsExactly("Buchanan", "Davolio", "Fuller");
        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.getContent())
                .extracting(employee -> employee.getSubordinates().stream().map(Employee::getId).sorted().toList())
                .containsExactly(List.of(3, 4), List.of(), List.of(2, 5));
        assertThat(page.getContent())
                .extracting(employee -> employee.getTerritories().stream().map(Territory::getId).sorted().toList())
                .containsExactly(List.of("T01", "T02"), List.of("T02", "T04"), List.of("T01"));
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void aManyToManyOnARowWithATextKey() {
        Page<Customer> page = page(Queries.CUSTOMERS, Customer.class, 5, "include", "demographics");

        assertThat(page.getContent()).extracting(Customer::getId).containsExactly("FRUIT", "ALFKI", "BONAP", "ERNSH", "HANAR");
        assertThat(page.getContent())
                .extracting(customer -> customer.getDemographics().stream().map(CustomerDemographic::getId).sorted().toList())
                .containsExactly(
                        List.of("ONLINE", "RETAIL", "WHOLE"),
                        List.of("RETAIL"),
                        List.of("ONLINE", "RETAIL"),
                        List.of("WHOLE"),
                        List.of());
    }

    @Test
    void aListOfAnotherEntity() {
        Page<Category> page = page(Queries.CATEGORIES, Category.class, 10, "include", "products");

        assertThat(page.getContent()).extracting(Category::getName).containsExactly("Beverages", "Condiments", "Seafood");
        assertThat(page.getContent())
                .extracting(category -> category.getProducts().stream().map(Product::getId).sorted().toList())
                .containsExactly(List.of(1, 2), List.of(3, 6, 8), List.of(4, 5, 7));
    }

    @Test
    void aListAndASingleRelationAreLoadedTogether() {
        Page<Order> page = orderPage(0, 4, "include", "customer,details", "sort", "order_date");

        assertThat(page.getContent()).allMatch(order -> Hibernate.isInitialized(order.getCustomer()));
        assertThat(page.getContent()).allMatch(order -> Hibernate.isInitialized(order.getDetails()));
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void oneListDeclaredAsAListIsLoadedWithThePage() {
        Page<Customer> page = page(Queries.CUSTOMERS, Customer.class, 3, "include", "orders");

        assertThat(page.getContent()).extracting(customer -> customer.getOrders().size()).containsExactly(3, 3, 3);
    }

    @Test
    void hibernateCannotFetchTwoListsDeclaredAsListsInTheSameQuery() {
        assertThatThrownBy(() -> page(Queries.CUSTOMERS, Customer.class, 3, "include", "orders,demographics"))
                .hasRootCauseInstanceOf(MultipleBagFetchException.class)
                .hasMessageContaining("cannot simultaneously fetch multiple bags");
    }

    @Test
    void aListIsLoadedWhenThePageIsSortedOnARelation() {
        Page<Order> page = orderPage(0, 4, "include", "details", "sort", "company,order_date");

        assertThat(orderIdsOf(page.getContent())).containsExactly(7, 8, 9, 1);
        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).allMatch(order -> Hibernate.isInitialized(order.getDetails()));
    }

    @Test
    void aFilterThroughTheSameListDoesNotRestrictTheLoadedList() {
        Page<Order> page = orderPage(0, 4, "include", "details", "filter[category]", "Seafood", "sort", "order_date");

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(orderIdsOf(page.getContent())).containsExactly(1, 2, 5, 8);
        assertThat(page.getContent()).extracting(order -> order.getDetails().size()).containsExactly(2, 3, 3, 2);
    }

    @Test
    void withoutIncludeEachListCostsAQuery() {
        Page<Order> page = orderPage(0, 4, "sort", "order_date");

        page.getContent().forEach(order -> order.getDetails().size());

        assertThat(Database.statements()).isEqualTo(6);
    }
}
