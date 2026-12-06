package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static org.assertj.core.api.Assertions.assertThat;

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
import java.util.stream.IntStream;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class IncludeListTests extends IntegrationTestBase {

    private <T> Page<T> page(UrlQueryDeclaration<T> declaration, Class<T> type, int size, String... keysAndValues) {
        ParsedQuery<T> query = read(declaration, keysAndValues);
        return repository(type).findAll(Translator.of(query).filters(), PageRequest.of(0, size, Translator.of(query).sort()));
    }

    @Test
    void aListIsLoadedWithTheRowsOfThePageInOneQuery() {
        Page<Order> page = orderPage(0, 4, "include", "details", "sort", "order_date");

        assertThat(orderIdsOf(page.getContent())).containsExactly(1, 2, 3, 4);
        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).extracting(order -> order.getDetails().size()).containsExactly(2, 3, 1, 2);
        assertThat(Database.statements()).isEqualTo(3);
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
        assertThat(Database.statements()).isEqualTo(3);
    }

    @Test
    void aSelfReferenceAndAManyToManyCostOneQueryEach() {
        Page<Employee> page = page(Queries.EMPLOYEES, Employee.class, 3, "include", "subordinates,territories");

        assertThat(page.getContent()).extracting(Employee::getLastName).containsExactly("Buchanan", "Davolio", "Fuller");
        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.getContent())
                .extracting(employee -> employee.getSubordinates().stream().map(Employee::getId).sorted().toList())
                .containsExactly(List.of(3, 4), List.of(), List.of(2, 5));
        assertThat(page.getContent())
                .extracting(employee -> employee.getTerritories().stream().map(Territory::getId).sorted().toList())
                .containsExactly(List.of("T01", "T02"), List.of("T02", "T04"), List.of("T01"));
        assertThat(Database.statements()).isEqualTo(4);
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
        assertThat(page.getContent()).extracting(order -> order.getDetails().size()).containsExactly(2, 3, 1, 2);
        assertThat(Database.statements()).isEqualTo(3);
    }

    @Test
    void oneListDeclaredAsAListIsLoadedWithThePage() {
        Page<Customer> page = page(Queries.CUSTOMERS, Customer.class, 3, "include", "orders");

        assertThat(page.getContent()).extracting(customer -> customer.getOrders().size()).containsExactly(3, 3, 3);
    }

    @Test
    void twoListsOfThePageCostOneQueryEach() {
        Page<Customer> page = page(Queries.CUSTOMERS, Customer.class, 3, "include", "orders,demographics");

        assertThat(page.getContent()).extracting(customer -> customer.getOrders().stream().map(Order::getId).sorted().toList())
                .containsExactly(List.of(7, 8, 9), List.of(1, 2, 11), List.of(3, 4, 12));
        assertThat(page.getContent())
                .extracting(customer -> customer.getDemographics().stream().map(CustomerDemographic::getId).sorted().toList())
                .containsExactly(List.of("ONLINE", "RETAIL", "WHOLE"), List.of("RETAIL"), List.of("ONLINE", "RETAIL"));
        assertThat(Database.statements()).isEqualTo(4);
    }

    @Test
    void aListIsLoadedWhenThePageIsSortedOnARelation() {
        Page<Order> page = orderPage(0, 4, "include", "details", "sort", "company,order_date");

        assertThat(orderIdsOf(page.getContent())).containsExactly(7, 8, 9, 1);
        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(page.getContent()).extracting(order -> order.getDetails().size()).containsExactly(2, 2, 3, 2);
    }

    @Test
    void aFilterThroughTheSameListDoesNotRestrictTheLoadedList() {
        Page<Order> page = orderPage(0, 4, "include", "details", "filter[category][some]", "Seafood", "sort", "order_date");

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(orderIdsOf(page.getContent())).containsExactly(1, 2, 5, 8);
        assertThat(page.getContent()).extracting(order -> order.getDetails().size()).containsExactly(2, 3, 3, 2);
    }

    @Test
    void aListIsLoadedWhenEveryRowIsSortedOnARelation() {
        List<Integer> ids = orderIds("include", "details", "sort", "company,-freight");

        assertThat(ids).hasSize(12).doesNotHaveDuplicates();
        assertThat(ids.subList(0, 3)).containsExactlyInAnyOrder(7, 8, 9);
    }

    @Test
    void everyWayOfReadingGivesEachRowOnce() {
        ParsedQuery<Order> query = order("include", "details", "sort", "freight,order_date");

        List<Integer> read = orderIdsOf(orders.findAll(Translator.of(query).filters(), Translator.of(query).sort()));
        assertThat(read).containsExactlyInAnyOrderElementsOf(IntStream.rangeClosed(1, 12).boxed().toList());
        assertThat(orderIdsOf(orders.findBy(Translator.of(query).filters(), found -> found.sortBy(Translator.of(query).sort()).all()))).isEqualTo(read);
        List<Integer> streamed = orders.findBy(
                Translator.of(query).filters(), found -> found.sortBy(Translator.of(query).sort()).stream().map(Order::getId).toList());
        assertThat(streamed).isEqualTo(read);
        assertThat(orders.findOne(Translator.of(query).filters().and((root, q, cb) -> cb.equal(root.get("id"), 2))))
                .hasValueSatisfying(found -> assertThat(found.getDetails()).hasSize(3));
        assertThat(orders.count(Translator.of(query).filters())).isEqualTo(12);
    }

    @Test
    void aPageAfterTheSameQueryWithoutPageKeepsItsSize() {
        String[] parameters = {"include", "details", "filter[freight_min]", "0", "sort", "freight"};
        int every = orderIds(parameters).size();
        entityManager.clear();

        assertThat(every).isGreaterThan(3);
        assertThat(orderPage(0, 3, parameters).getContent()).hasSize(3);
    }

    @Test
    void aListReadWithoutIncludeCostsTheSameSingleQuery() {
        Page<Order> page = orderPage(0, 4, "sort", "order_date");

        page.getContent().forEach(order -> order.getDetails().size());

        assertThat(Database.statements()).isEqualTo(3);
    }
}
