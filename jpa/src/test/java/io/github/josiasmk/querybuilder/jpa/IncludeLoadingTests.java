package io.github.josiasmk.querybuilder.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.josiasmk.querybuilder.jpa.utils.Database;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

class IncludeLoadingTests extends IntegrationTestBase {

    private Specification<Order> specification(String... keysAndValues) {
        return ((Query<Order>) order(keysAndValues)).specification();
    }

    private static boolean detailsLoaded(Order order) {
        return Hibernate.isInitialized(order.getDetails());
    }

    @Test
    void aPageLoadsTheToManyRelationOfEveryOrderInOneMoreStatement() {
        Page<Order> page = orders.findAll(specification("include", "details"), PageRequest.of(0, 5));

        assertThat(page.getContent()).hasSize(5).allMatch(IncludeLoadingTests::detailsLoaded);
        assertThat(page.getTotalElements()).isEqualTo(12);
        assertThat(Database.statements()).isEqualTo(3);
    }

    @Test
    void nothingIsLoadedWithoutInclude() {
        Page<Order> page = orders.findAll(specification(), PageRequest.of(0, 5));

        assertThat(page.getContent()).hasSize(5).noneMatch(IncludeLoadingTests::detailsLoaded);
    }

    @Test
    void theRelationOfARelationIsLoadedToo() {
        Page<Order> page = orders.findAll(specification("include", "details_product"), PageRequest.of(0, 5));

        assertThat(page.getContent()).allMatch(IncludeLoadingTests::detailsLoaded);
        assertThat(page.getContent().stream().flatMap(order -> order.getDetails().stream()))
                .isNotEmpty()
                .allMatch(detail -> Hibernate.isInitialized(detail.getProduct()));
    }

    @Test
    void findOneLoadsTheRelation() {
        Specification<Order> thisOne = (root, criteria, cb) -> cb.equal(root.get("id"), 1);

        Optional<Order> found = orders.findOne(specification("include", "details").and(thisOne));

        assertThat(found).hasValueSatisfying(order -> assertThat(detailsLoaded(order)).isTrue());
    }

    @Test
    void findByLoadsTheRelationForAllFirstAndPage() {
        Specification<Order> specification = specification("include", "details");

        List<Order> all = orders.findBy(specification, query -> query.all());
        entityManager.clear();
        Optional<Order> first = orders.findBy(specification, query -> query.first());
        entityManager.clear();
        Page<Order> page = orders.findBy(specification, query -> query.page(PageRequest.of(0, 5)));

        assertThat(all).hasSize(12).allMatch(IncludeLoadingTests::detailsLoaded);
        assertThat(first).hasValueSatisfying(order -> assertThat(detailsLoaded(order)).isTrue());
        assertThat(page.getContent()).hasSize(5).allMatch(IncludeLoadingTests::detailsLoaded);
    }

    @Test
    void ordersAlreadyInTheSessionAreLoadedToo() {
        orders.findAll();
        assertThat(orders.findAll()).noneMatch(IncludeLoadingTests::detailsLoaded);

        Page<Order> page = orders.findAll(specification("include", "details"), PageRequest.of(0, 5));

        assertThat(page.getContent()).hasSize(5).allMatch(IncludeLoadingTests::detailsLoaded);
    }

    @Test
    void theNextReadsDoNotLoadTheRelation() {
        orders.findAll(specification("include", "details"), PageRequest.of(0, 5));
        entityManager.clear();

        List<Order> others = orders.findAll();
        entityManager.clear();
        Order one = orders.findById(1).orElseThrow();

        assertThat(others).noneMatch(IncludeLoadingTests::detailsLoaded);
        assertThat(detailsLoaded(one)).isFalse();
    }

    @Test
    void theLastPageWithoutACountDoesNotLeakEither() {
        Page<Order> last = orders.findAll(specification("include", "details"), PageRequest.of(2, 5));
        assertThat(last.getContent()).hasSize(2).allMatch(IncludeLoadingTests::detailsLoaded);
        entityManager.clear();

        Order one = orders.findById(1).orElseThrow();

        assertThat(detailsLoaded(one)).isFalse();
    }

    @Test
    void aReadOfColumnsInBetweenDoesNotLeak() {
        orders.findAll(specification("include", "details"), PageRequest.of(0, 5));
        entityManager.clear();
        entityManager.createQuery("select o.id from " + Order.class.getName() + " o", Integer.class).getResultList();

        assertThat(orders.findAll()).noneMatch(IncludeLoadingTests::detailsLoaded);
    }

    @Test
    void aSecondQueryInTheSameSessionOnlyLoadsWhatItAsked() {
        orders.findAll(specification("include", "details"), PageRequest.of(0, 5));
        entityManager.clear();

        Page<Order> page = orders.findAll(specification(), PageRequest.of(0, 5));

        assertThat(page.getContent()).noneMatch(IncludeLoadingTests::detailsLoaded);
    }

    @Test
    void onlyTheOrdersOfThePageAreLoadedWhenOthersAreAlreadyInTheSession() {
        List<Order> everyOrder = orders.findAll();

        Page<Order> page = orders.findAll(specification("include", "details"), PageRequest.of(0, 5));

        assertThat(page.getContent()).hasSize(5).allMatch(IncludeLoadingTests::detailsLoaded);
        assertThat(everyOrder).filteredOn(IncludeLoadingTests::detailsLoaded).hasSize(5);
    }

    @Test
    void anApplicationWithoutTheBatchSettingStillGetsOneStatementForTheLines() {
        try (SessionFactory factory = Database.factoryWithoutBatchSetting();
                EntityManager own = factory.createEntityManager()) {
            Database.clearMeasures();
            SimpleJpaRepository<Order, Integer> repository = new SimpleJpaRepository<>(Order.class, own);

            Page<Order> page = repository.findAll(specification("include", "details"), PageRequest.of(0, 5));

            assertThat(page.getContent()).hasSize(5).allMatch(IncludeLoadingTests::detailsLoaded);
            assertThat(Database.sql().stream().filter(sql -> sql.contains("order_details"))).hasSize(1);
        }
    }

    @Test
    void theLoadedDetailsAreTheOnesOfEachOrder() {
        Page<Order> page = orders.findAll(specification("include", "details"), PageRequest.of(0, 5));

        for (Order order : page.getContent()) {
            Order reloaded = fresh(order.getId());
            assertThat(order.getDetails().stream().map(detail -> detail.getProduct().getId()).sorted().toList())
                    .isNotEmpty()
                    .isEqualTo(reloaded.getDetails().stream().map(detail -> detail.getProduct().getId()).sorted().toList());
        }
    }

    private Order fresh(int id) {
        EntityManager other = Database.entityManager();
        try {
            Order order = other.find(Order.class, id);
            Hibernate.initialize(order.getDetails());
            return order;
        } finally {
            other.close();
        }
    }
}
