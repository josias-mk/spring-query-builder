package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.hibernateFilter;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import com.example.northwind.order.Shipper;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.UnknownFilterException;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

class HibernateFilterTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Order> ORDERS = UrlQuery.of(Jpa.model(Order.class))
            .filterables(
                    bind("customer", "customer.id"),
                    hibernateFilter("min_freight", "minFreight"),
                    hibernateFilter("min_freight_again", "minFreight"),
                    hibernateFilter("unknown", "nothing"),
                    hibernateFilter("no_parameter", "withoutParameter"))
            .build();

    private final TransactionTemplate transaction = new TransactionTemplate(new JpaTransactionManager(Database.factory()));
    private final EntityManager shared = SharedEntityManagerCreator.createSharedEntityManager(Database.factory());
    private final SimpleJpaRepository<Order, Integer> inTransaction = new SimpleJpaRepository<>(Order.class, shared);

    private List<Integer> all(ParsedQuery<Order> query) {
        return inTransaction.findAll(Translator.of(query).filters(), Sort.by("id")).stream().map(Order::getId).toList();
    }

    private List<Integer> filtered(String... keysAndValues) {
        ParsedQuery<Order> query = read(ORDERS, keysAndValues);
        return transaction.execute(status -> all(query));
    }

    private boolean filterStillEnabledAfterTheTransaction(Runnable reading) {
        AtomicBoolean enabled = new AtomicBoolean(true);
        try {
            transaction.executeWithoutResult(status -> {
                Session session = shared.unwrap(Session.class);
                try {
                    reading.run();
                } finally {
                    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                        @Override
                        public void afterCompletion(int outcome) {
                            enabled.set(session.getEnabledFilter("minFreight") != null);
                        }
                    });
                }
            });
        } catch (RuntimeException expected) {
            return enabled.get();
        }
        return enabled.get();
    }

    @Test
    void theFilterOfTheEntityAppliesWithTheValueOfTheUrl() {
        assertThat(filtered("filter[min_freight]", "20")).containsExactly(1, 2, 5, 7, 8, 10, 12);
    }

    @Test
    void theFilterIsDisabledWhenTheTransactionEnds() {
        ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

        assertThat(filterStillEnabledAfterTheTransaction(() -> all(query))).isFalse();
        assertThat(filtered()).hasSize(12);
    }

    @Test
    void theFilterIsDisabledWhenTheReadingFails() {
        ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

        assertThat(filterStillEnabledAfterTheTransaction(() -> {
                    all(query);
                    throw new UnsupportedOperationException("boom");
                }))
                .isFalse();
    }

    @Test
    void aQueryReadTwiceInOneTransactionKeepsTheFilter() {
        ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

        List<List<Integer>> twice = transaction.execute(status -> List.of(all(query), all(query)));

        assertThat(twice).containsExactly(List.of(1, 2, 5, 7, 8, 10, 12), List.of(1, 2, 5, 7, 8, 10, 12));
    }

    @Test
    void theTotalOfAPageIsFilteredTooAndTheOtherFiltersStillApply() {
        ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20", "filter[customer]", "ALFKI");

        Page<Order> page = transaction.execute(status ->
                inTransaction.findAll(Translator.of(query).filters(), PageRequest.of(0, 1, Sort.by("id"))));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Order::getId).containsExactly(1);
    }

    @Test
    void withoutAHibernateFilterInTheUrlNoTransactionIsNeeded() {
        assertThat(all(read(ORDERS, "filter[customer]", "ALFKI"))).containsExactly(1, 2, 11);
        assertThat(all(read(ORDERS, "filter[min_freight]", ""))).hasSize(12);
    }

    @Test
    void aReadingWithoutTransactionIsRefusedInsteadOfBeingLeftUnfiltered() {
        ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

        assertThatThrownBy(() -> all(query))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("a Hibernate filter needs a transaction: annotate the method with @Transactional");
    }

    private static SessionFactory factoryWithoutTheFilter() {
        Configuration configuration = new Configuration().addAnnotatedClass(Shipper.class);
        Database.jdbcProperties().forEach(configuration::setProperty);
        return configuration.setProperty("hibernate.hbm2ddl.auto", "none").buildSessionFactory();
    }

    @Test
    void severalEntityManagersInTheTransactionUseTheOneThatDefinesTheFilter() {
        SessionFactory other = factoryWithoutTheFilter();
        try {
            ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

            List<Integer> ids = transaction.execute(status -> {
                EntityManager second = other.createEntityManager();
                TransactionSynchronizationManager.bindResource(other, new EntityManagerHolder(second));
                try {
                    return all(query);
                } finally {
                    TransactionSynchronizationManager.unbindResource(other);
                    second.close();
                }
            });

            assertThat(ids).hasSize(7);
        } finally {
            other.close();
        }
    }

    @Test
    void twoEntityManagersThatDefineTheFilterAreRefused() {
        ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "20");

        assertThatThrownBy(() -> transaction.execute(status -> {
            EntityManager second = Database.factory().createEntityManager();
            Object key = new Object();
            TransactionSynchronizationManager.bindResource(key, new EntityManagerHolder(second));
            try {
                return all(query);
            } finally {
                TransactionSynchronizationManager.unbindResource(key);
                second.close();
            }
        }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter min_freight: 2 EntityManagers of the transaction define the Hibernate filter minFreight, exactly one is needed");
    }

    @Test
    void anUnreadableValueIsRefusedAndNothingIsEnabled() {
        assertThatThrownBy(() -> filtered("filter[min_freight]", "much"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class,
                        e -> assertThat(e.parameter()).isEqualTo("filter.min_freight"));

        assertThat(filterStillEnabledAfterTheTransaction(() -> all(read(ORDERS, "filter[min_freight]", "much")))).isFalse();
    }

    @Test
    void aFilterAlreadyEnabledByTheApplicationIsNotChangedByTheUrl() {
        ParsedQuery<Order> query = read(ORDERS, "filter[min_freight]", "0");

        transaction.executeWithoutResult(status -> {
            shared.unwrap(Session.class).enableFilter("minFreight").setParameter("min", new BigDecimal("60"));

            assertThatThrownBy(() -> all(query))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("is already enabled, the URL cannot change it");
            assertThat(shared.unwrap(Session.class).getEnabledFilter("minFreight")).isNotNull();
            assertThat(all(read(ORDERS))).containsExactly(2, 5, 12);
        });
    }

    @Test
    void twoParametersOfTheUrlCannotDriveTheSameHibernateFilter() {
        assertThatThrownBy(() -> filtered("filter[min_freight]", "20", "filter[min_freight_again]", "30"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("is already enabled");

        assertThat(filterStillEnabledAfterTheTransaction(
                        () -> all(read(ORDERS, "filter[min_freight]", "20", "filter[min_freight_again]", "30"))))
                .isFalse();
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
