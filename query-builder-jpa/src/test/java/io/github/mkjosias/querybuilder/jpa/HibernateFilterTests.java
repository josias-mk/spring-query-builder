package io.github.mkjosias.querybuilder.jpa;

import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.hibernateFilter;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.math.BigDecimal;
import java.util.List;
import org.hibernate.Session;
import org.hibernate.UnknownFilterException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class HibernateFilterTests extends IntegrationTestBase {

    private static final JpaUrlQuery<Order> ORDERS = JpaUrlQuery.of(Order.class)
            .filterable(
                    bind("customer", "customer.id"),
                    hibernateFilter("min_freight", "minFreight"),
                    hibernateFilter("min_freight_again", "minFreight"),
                    hibernateFilter("unknown", "nothing"),
                    hibernateFilter("no_parameter", "withoutParameter"))
            .build();

    @BeforeEach
    void begin() {
        entityManager.getTransaction().begin();
    }

    @AfterEach
    void rollback() {
        if (entityManager.getTransaction().isActive()) {
            entityManager.getTransaction().rollback();
        }
    }

    private List<Integer> all(JpaParsedQuery<Order> query) {
        return orders.findAll(query.where(), Sort.by("id")).stream().map(Order::getId).toList();
    }

    private List<Integer> filtered(String... keysAndValues) {
        JpaParsedQuery<Order> query = read(ORDERS, keysAndValues);
        return query.withHibernateFilters(entityManager, () -> all(query));
    }

    private boolean enabled() {
        return entityManager.unwrap(Session.class).getEnabledFilter("minFreight") != null;
    }

    @Test
    void theFilterOfTheEntityAppliesWithTheValueOfTheUrl() {
        assertThat(filtered("filter[min_freight]", "20")).containsExactly(1, 2, 5, 7, 8, 10, 12);
    }

    @Test
    void theFilterIsDisabledAfterTheReading() {
        filtered("filter[min_freight]", "20");

        assertThat(enabled()).isFalse();
        assertThat(all(read(ORDERS))).hasSize(12);
    }

    @Test
    void theFilterIsDisabledWhenTheReadingFails() {
        JpaParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

        assertThatThrownBy(() -> query.withHibernateFilters(entityManager, () -> {
                    throw new UnsupportedOperationException("boom");
                }))
                .isInstanceOf(UnsupportedOperationException.class);

        assertThat(enabled()).isFalse();
    }

    @Test
    void theTotalOfAPageIsFilteredTooAndTheOtherFiltersStillApply() {
        JpaParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20", "filter[customer]", "ALFKI");

        Page<Order> page = query.withHibernateFilters(
                entityManager, () -> orders.findAll(query.where(), PageRequest.of(0, 1, Sort.by("id"))));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Order::getId).containsExactly(1);
    }

    @Test
    void withoutAHibernateFilterInTheUrlNoTransactionIsNeeded() {
        entityManager.getTransaction().rollback();

        assertThat(filtered("filter[customer]", "ALFKI")).containsExactly(1, 2, 11);
        assertThat(filtered("filter[min_freight]", "")).hasSize(12);
    }

    @Test
    void aReadingWithoutTransactionIsRefusedInsteadOfBeingLeftUnfiltered() {
        entityManager.getTransaction().rollback();

        assertThatThrownBy(() -> filtered("filter[min_freight]", "20"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("a Hibernate filter needs a transaction: annotate the method with @Transactional");
    }

    @Test
    void aQueryRunOutsideWithHibernateFiltersIsRefused() {
        JpaParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

        assertThatThrownBy(() -> all(query))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("filter min_freight is a Hibernate filter");
        query.withHibernateFilters(entityManager, () -> all(query));
        assertThatThrownBy(() -> all(query)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anUnreadableValueIsRefusedAndNothingIsEnabled() {
        assertThatThrownBy(() -> filtered("filter[min_freight]", "much"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.parameter()).isEqualTo("filter.min_freight"));

        assertThat(enabled()).isFalse();
    }

    @Test
    void aFilterAlreadyEnabledByTheApplicationIsNotChangedByTheUrl() {
        entityManager.unwrap(Session.class).enableFilter("minFreight").setParameter("min", new BigDecimal("60"));

        assertThatThrownBy(() -> filtered("filter[min_freight]", "0"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("is already enabled, the URL cannot change it");

        assertThat(enabled()).isTrue();
        assertThat(all(read(ORDERS))).containsExactly(2, 5, 12);
    }

    @Test
    void twoParametersOfTheUrlCannotDriveTheSameHibernateFilter() {
        assertThatThrownBy(() -> filtered("filter[min_freight]", "20", "filter[min_freight_again]", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("is already enabled");

        assertThat(enabled()).isFalse();
    }

    @Test
    void aHibernateFilterThatDoesNotExistOrHasNoParameterIsRefused() {
        assertThatThrownBy(() -> filtered("filter[unknown]", "1")).isInstanceOf(UnknownFilterException.class);
        assertThatThrownBy(() -> filtered("filter[no_parameter]", "1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter no_parameter: the Hibernate filter withoutParameter must have exactly one parameter, "
                        + "it has 0");
    }

    @Test
    void aComparisonInTheUrlIsRefused() {
        assertThatThrownBy(() -> read(ORDERS, "filter[min_freight][gt]", "20")).isInstanceOf(UnknownParameterException.class);
    }
}
