package io.github.mkjosias.querybuilder.jpa;

import static io.github.mkjosias.querybuilder.condition.Conditions.field;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.rule;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.allMatch;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.anyMatch;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.by;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.byCondition;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.spec;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.customer.Customer;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderStatus;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

class CustomRulesTests extends IntegrationTestBase {

    private static final Specification<Order> SHIPPED =
            (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);

    @SuppressWarnings("unchecked")
    private static final JpaIncludeRule<Customer> SHIPPED_ORDERS = (root, cb) -> {
        Join<Customer, Order> join = (Join<Customer, Order>) root.<Customer, Order>fetch("orders", JoinType.LEFT);
        join.on(cb.equal(join.get("status"), OrderStatus.SHIPPED));
    };

    private static final JpaUrlQuery<Customer> CUSTOMERS = JpaUrlQuery.of(Customer.class)
            .sortable(
                    property("company_name"),
                    rule("name_length", (root, cb, ascending) -> ascending
                            ? cb.asc(cb.length(root.get("companyName")))
                            : cb.desc(cb.length(root.get("companyName")))))
            .includable(rule("shipped_orders", SHIPPED_ORDERS))
            .build();

    private static final JpaUrlQuery<Order> ORDERS = JpaUrlQuery.of(Order.class)
            .filterable(
                    property("customer", "customer.id"),
                    rule("shipped", spec(SHIPPED)),
                    rule("cancelled", by(raw -> (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.CANCELLED))),
                    rule("done", anyMatch(spec(SHIPPED), by(raw -> (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.CANCELLED)))),
                    rule("bonap_shipped", allMatch(spec(SHIPPED), by(raw -> (order, query, cb) -> cb.equal(order.get("customer").get("id"), "BONAP")))),
                    rule("unshipped_date", byCondition((raw, conversion) -> field(Order::getShippedDate).isEmpty())),
                    rule("from", byCondition((raw, conversion) -> field(Order::getOrderDate).atLeast(conversion.convert(raw, LocalDate.class)))))
            .build();

    private List<Integer> found(String... keysAndValues) {
        JpaParsedQuery<Order> query = read(ORDERS, keysAndValues);
        return orders.findAll(query.where(), query.sort()).stream().map(Order::getId).sorted().toList();
    }

    @Test
    void aSpecificationIsAFilter() {
        assertThat(found("filter[shipped]", "1")).containsExactly(1, 2, 3, 5, 7, 8, 10, 11);
    }

    @Test
    void aSpecificationIsCombinedWithTheOtherFilters() {
        assertThat(found("filter[customer]", "BONAP", "filter[shipped]", "1")).containsExactly(3);
    }

    @Test
    void aRuleWrittenWithTheValueOfTheUrl() {
        assertThat(found("filter[cancelled]", "1")).containsExactly(6);
    }

    @Test
    void specificationsAreJoinedWithOr() {
        assertThat(found("filter[done]", "1")).containsExactly(1, 2, 3, 5, 6, 7, 8, 10, 11);
    }

    @Test
    void specificationsAreJoinedWithAnd() {
        assertThat(found("filter[bonap_shipped]", "1")).containsExactly(3);
    }

    @Test
    void aConditionWrittenWithTheWordsOfTheLibraryIsARule() {
        assertThat(found("filter[unshipped_date]", "1")).containsExactly(4, 6, 9, 12);
    }

    @Test
    void aConditionRuleUsesTheConversionOfTheDeclaration() {
        assertThat(found("filter[from]", "2026-06-01")).containsExactly(10, 11, 12);
        assertThatThrownBy(() -> found("filter[from]", "yesterday"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.parameter()).isEqualTo("filter.from"));
    }

    @Test
    void anIncludeOfTheApplicationLoadsAListWithItsOwnConditionAndAPage() {
        JpaParsedQuery<Customer> query = read(CUSTOMERS, "include", "shipped_orders", "sort", "company_name");

        Database.clearMeasures();
        Page<Customer> page = customers.findAll(query.where(), PageRequest.of(0, 3, query.sort()));

        assertThat(Database.statements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Customer::getId).containsExactly("FRUIT", "ALFKI", "BONAP");
        assertThat(page.getTotalElements()).isEqualTo(5);
        assertThat(page.getContent()).allMatch(customer -> Hibernate.isInitialized(customer.getOrders()));
        Map<String, List<Integer>> loaded = page.getContent().stream().collect(Collectors.toMap(
                Customer::getId, customer -> customer.getOrders().stream().map(Order::getId).sorted().toList()));
        assertThat(loaded)
                .containsEntry("FRUIT", List.of(7, 8))
                .containsEntry("ALFKI", List.of(1, 2, 11))
                .containsEntry("BONAP", List.of(3));
    }

    @Test
    void aSortOfTheApplicationOrdersByAnExpressionAndKeepsTheTotal() {
        JpaParsedQuery<Customer> query = read(CUSTOMERS, "sort", "-name_length");

        Page<Customer> page = customers.findAll(query.where(), PageRequest.of(0, 3, query.sort()));

        assertThat(page.getContent()).extracting(Customer::getId).containsExactly("ALFKI", "FRUIT", "HANAR");
        assertThat(page.getTotalElements()).isEqualTo(5);
    }

    @Test
    void aSortOfTheApplicationCanBeMixedWithAnOrdinaryOne() {
        JpaParsedQuery<Customer> query = read(CUSTOMERS, "sort", "name_length,company_name");

        List<Customer> found = customers.findAll(query.where(), query.sort());

        assertThat(found).extracting(Customer::getId).containsExactly("BONAP", "ERNSH", "HANAR", "FRUIT", "ALFKI");
    }
}
