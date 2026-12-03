package io.github.mkjosias.querybuilder.jpa;

import static io.github.mkjosias.querybuilder.condition.Conditions.field;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.custom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.customer.Customer;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderStatus;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

class CustomQueriesTests extends IntegrationTestBase {

    private static final Specification<Order> SHIPPED =
            (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.SHIPPED);
    private static final Specification<Order> CANCELLED =
            (order, query, cb) -> cb.equal(order.get("status"), OrderStatus.CANCELLED);
    private static final Specification<Order> BONAP =
            (order, query, cb) -> cb.equal(order.get("customer").get("id"), "BONAP");

    @SuppressWarnings("unchecked")
    private static final JpaIncludeQuery<Customer> SHIPPED_ORDERS = (root, cb) -> {
        Join<Customer, Order> join = (Join<Customer, Order>) root.<Customer, Order>fetch("orders", JoinType.LEFT);
        join.on(cb.equal(join.get("status"), OrderStatus.SHIPPED));
    };

    private static final JpaUrlQuery<Customer> CUSTOMERS = JpaUrlQuery.of(Customer.class)
            .sortable(
                    bind("company_name"),
                    custom("name_length", (root, cb, ascending) -> ascending
                            ? cb.asc(cb.length(root.get("companyName")))
                            : cb.desc(cb.length(root.get("companyName")))))
            .includable(custom("shipped_orders", SHIPPED_ORDERS))
            .build();

    private static final JpaUrlQuery<Order> ORDERS = JpaUrlQuery.of(Order.class)
            .filterable(
                    bind("customer", "customer.id"),
                    custom("shipped", (Boolean shipped) -> shipped ? SHIPPED : Specification.not(SHIPPED)),
                    custom("status_is", (OrderStatus status) -> (order, query, cb) -> cb.equal(order.get("status"), status)),
                    custom("done", (Boolean done) -> done ? SHIPPED.or(CANCELLED) : Specification.not(SHIPPED.or(CANCELLED))),
                    custom("bonap_shipped", (Boolean only) -> only ? SHIPPED.and(BONAP) : Specification.not(SHIPPED.and(BONAP))),
                    UrlQuery.custom("unshipped_date", (raw, conversion) -> field(Order::getShippedDate).isEmpty()),
                    custom("from", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date)),
                    custom("from_instant", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
                            .convert(raw -> Instant.parse(raw).atZone(ZoneId.of("Europe/Paris")).toLocalDate()),
                    custom("from_past", (LocalDate date) -> (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("orderDate"), date))
                            .validate(date -> date.getYear() >= 2026, "the date is before 2026")
                            .validate(date -> !date.isAfter(LocalDate.of(2026, 12, 31)), "the date is after 2026"),
                    custom("min_freight", new MinFreight()),
                    custom("country_city", new CountryCity()))
            .build();

    private static final class MinFreight implements JpaFilterQuery<Order, BigDecimal> {

        @Override
        public Specification<Order> condition(BigDecimal minimum) {
            return (order, query, cb) -> cb.greaterThanOrEqualTo(order.get("freight"), minimum);
        }
    }

    private record CountryAndCity(String country, String city) {}

    private static final class CountryCity implements JpaFilterQuery<Order, CountryAndCity> {

        @Override
        public CountryAndCity convert(String raw) {
            String[] parts = raw.split(":", 2);
            if (parts.length != 2) {
                throw new IllegalArgumentException("expected country:city");
            }
            return new CountryAndCity(parts[0], parts[1]);
        }

        @Override
        public void validate(CountryAndCity place) {
            if (place.city().isBlank()) {
                throw new IllegalArgumentException("the city is empty");
            }
        }

        @Override
        public Specification<Order> condition(CountryAndCity place) {
            return (order, query, cb) -> cb.and(
                    cb.equal(order.get("customer").get("address").get("country"), place.country()),
                    cb.equal(order.get("customer").get("address").get("city"), place.city()));
        }
    }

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
    void aQueryReceivesTheValueOfTheUrlConvertedToTheTypeOfItsLambda() {
        assertThat(found("filter[status_is]", "CANCELLED")).containsExactly(6);
        assertThatThrownBy(() -> found("filter[status_is]", "LOST"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.parameter()).isEqualTo("filter.status_is"));
    }

    @Test
    void aBooleanAcceptsTheWordsOfAFormAndRefusesTheRest() {
        assertThat(found("filter[shipped]", "true")).containsExactly(1, 2, 3, 5, 7, 8, 10, 11);
        assertThat(found("filter[shipped]", "on")).containsExactly(1, 2, 3, 5, 7, 8, 10, 11);
        assertThat(found("filter[shipped]", "0")).containsExactly(4, 6, 9, 12);
        assertThat(found("filter[shipped]", "false")).containsExactly(4, 6, 9, 12);
        assertThatThrownBy(() -> found("filter[shipped]", "banana"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.getMessage()).contains("unreadable value: banana"));
    }

    @Test
    void aConvertOfYourOwnReplacesTheConversionOfTheType() {
        assertThat(found("filter[from_instant]", "2026-05-31T23:30:00Z")).containsExactly(10, 11, 12);
        assertThatThrownBy(() -> found("filter[from]", "2026-05-31T23:30:00Z"))
                .isInstanceOf(InvalidFilterValueException.class);
        assertThatThrownBy(() -> found("filter[from_instant]", "2026-06-01"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.getMessage()).contains("unreadable value: 2026-06-01"));
    }

    @Test
    void everyValidationRunsAndTheFirstThatFailsGivesItsMessage() {
        assertThat(found("filter[from_past]", "2026-06-01")).containsExactly(10, 11, 12);
        assertThatThrownBy(() -> found("filter[from_past]", "2025-06-01"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.getMessage()).contains("the date is before 2026"));
        assertThatThrownBy(() -> found("filter[from_past]", "2027-01-01"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.getMessage()).contains("the date is after 2026"));
    }

    @Test
    void aClassWithOnlyAConditionIsConvertedToTheTypeItDeclares() {
        assertThat(found("filter[min_freight]", "60")).containsExactly(2, 5, 12);
        assertThatThrownBy(() -> found("filter[min_freight]", "much"))
                .isInstanceOf(InvalidFilterValueException.class);
    }

    @Test
    void aClassConvertsAndValidatesWithItsOwnMethods() {
        assertThat(found("filter[country_city]", "France:Lyon")).containsExactly(7, 8, 9);
        assertThatThrownBy(() -> found("filter[country_city]", "France"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.getMessage()).contains("expected country:city"));
        assertThatThrownBy(() -> found("filter[country_city]", "France:"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.getMessage()).contains("the city is empty"));
    }

    @Test
    void aLambdaWithoutTheTypeOfItsValueIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> JpaUrlQuery.of(Order.class).filterable(custom("shipped", value -> SHIPPED)).build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter shipped: the type of the value is unknown: write it in the lambda, "
                        + "(LocalDate date) -> …, or give convert(…)");
    }

    @Test
    void aLambdaWithoutTheTypeOfItsValueIsAcceptedWithAConvertOfYourOwn() {
        JpaUrlQuery<Order> declared = JpaUrlQuery.of(Order.class)
                .filterable(custom("year", value -> (order, query, cb) -> cb.greaterThanOrEqualTo(
                                order.<LocalDate>get("orderDate"), LocalDate.of((Integer) value, 6, 1)))
                        .convert(Integer::valueOf))
                .build();

        JpaParsedQuery<Order> query = read(declared, "filter[year]", "2026");

        assertThat(orders.findAll(query.where()).stream().map(Order::getId).sorted().toList()).containsExactly(10, 11, 12);
    }

    @Test
    void aCustomFilterRefusesAComparisonInTheUrl() {
        assertThatThrownBy(() -> found("filter[from][gt]", "2026-06-01"))
                .isInstanceOf(io.github.mkjosias.querybuilder.error.UnknownParameterException.class);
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
    void aConditionWrittenWithTheWordsOfTheLibraryIsAQuery() {
        assertThat(found("filter[unshipped_date]", "1")).containsExactly(4, 6, 9, 12);
    }

    @Test
    void aConditionQueryUsesTheConversionOfTheDeclaration() {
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
