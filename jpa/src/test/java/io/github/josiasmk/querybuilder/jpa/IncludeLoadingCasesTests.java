package io.github.josiasmk.querybuilder.jpa;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import com.example.northwind.product.Product;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.utils.Crate;
import io.github.josiasmk.querybuilder.jpa.utils.CrateItem;
import io.github.josiasmk.querybuilder.jpa.utils.Database;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.josiasmk.querybuilder.jpa.utils.Queries;
import io.github.josiasmk.querybuilder.jpa.utils.Shelf;
import io.github.josiasmk.querybuilder.jpa.utils.ShelfItem;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

class IncludeLoadingCasesTests extends IntegrationTestBase {

    private static final QueryDeclaration<Customer, ?> CUSTOMERS_WITH_ORDER_LINES = QueryDeclaration.of(Jpa.model(Customer.class))
            .includables(bind("orders"), bind("orders_details", "orders.details"))
            .build();

    private static final QueryDeclaration<Crate, ?> CRATES = QueryDeclaration.of(Jpa.model(Crate.class))
            .includables(bind("items"), bind("tags"))
            .build();

    private static final QueryDeclaration<Shelf, ?> SHELVES = QueryDeclaration.of(Jpa.model(Shelf.class))
            .includables(bind("items"), bind("labels"))
            .build();

    @SuppressWarnings("unchecked")
    private <T> Specification<T> specification(QueryDeclaration<T, ?> declaration, String... keysAndValues) {
        return ((Query<T>) read(declaration, keysAndValues)).specification();
    }

    private long countOrdersOf(String customerId) {
        return entityManager
                .createQuery("select count(o) from " + Order.class.getName() + " o where o.customer.id = :id", Long.class)
                .setParameter("id", customerId)
                .getSingleResult();
    }

    @Test
    void anOwnerWithATextIdentifierGetsItsOrders() {
        Page<Customer> page =
                repository(Customer.class).findAll(specification(Queries.CUSTOMERS, "include", "orders", "sort", "company"), PageRequest.of(0, 3));

        long statements = Database.statements();

        assertThat(page.getContent()).hasSize(3).allMatch(customer -> Hibernate.isInitialized(customer.getOrders()));
        for (Customer customer : page.getContent()) {
            assertThat(customer.getOrders()).hasSize((int) countOrdersOf(customer.getId()));
        }
        assertThat(page.getContent()).anyMatch(customer -> !customer.getOrders().isEmpty());
        assertThat(statements).isEqualTo(3);
    }

    @Test
    void twoCollectionsAskedTogetherAreBothLoaded() {
        Page<Customer> page = repository(Customer.class)
                .findAll(specification(Queries.CUSTOMERS, "include", "orders,demographics", "sort", "company"), PageRequest.of(0, 3));

        assertThat(page.getContent())
                .hasSize(3)
                .allMatch(customer -> Hibernate.isInitialized(customer.getOrders()))
                .allMatch(customer -> Hibernate.isInitialized(customer.getDemographics()));
        assertThat(Database.statements()).isEqualTo(4);
    }

    @Test
    void aCollectionInsideACollectionIsLoaded() {
        Page<Customer> page = repository(Customer.class)
                .findAll(specification(CUSTOMERS_WITH_ORDER_LINES, "include", "orders_details"), PageRequest.of(0, 4));

        assertThat(page.getContent()).hasSize(4);
        assertThat(page.getContent().stream().flatMap(customer -> customer.getOrders().stream()))
                .isNotEmpty()
                .allMatch(order -> Hibernate.isInitialized(order.getDetails()));
    }

    @Test
    void aRelationToTheSameEntityAndAManyToManyAreLoaded() {
        Page<Employee> page = repository(Employee.class)
                .findAll(specification(Queries.EMPLOYEES, "include", "manager,subordinates,territories"), PageRequest.of(0, 5));

        assertThat(page.getContent())
                .hasSize(5)
                .allMatch(employee -> Hibernate.isInitialized(employee.getSubordinates()))
                .allMatch(employee -> Hibernate.isInitialized(employee.getTerritories()))
                .allMatch(employee -> Hibernate.isInitialized(employee.getManager()));
    }

    @Test
    void aCollectionOfPlainValuesIsLoadedForTheSubclassesToo() {
        Page<Product> page = repository(Product.class).findAll(specification(Queries.PRODUCTS, "include", "tags"), PageRequest.of(0, 6));

        assertThat(page.getContent()).hasSize(6).allMatch(product -> Hibernate.isInitialized(product.getTags()));
        assertThat(Database.statements()).isEqualTo(3);
    }

    @Test
    void anOwnerWithACompositeIdentifierAndNoGettersGetsItsCollections() {
        entityManager.getTransaction().begin();
        for (int slot = 1; slot <= 4; slot++) {
            Crate crate = new Crate("north", slot);
            crate.items().add(new CrateItem(slot * 10, "item of " + slot));
            crate.items().add(new CrateItem(slot * 10 + 1, "second item of " + slot));
            crate.tags().add("tag of " + slot);
            entityManager.persist(crate);
        }
        entityManager.flush();
        entityManager.clear();
        Database.clearMeasures();

        Page<Crate> page = repository(Crate.class).findAll(specification(CRATES, "include", "items,tags"), PageRequest.of(0, 3));
        entityManager.getTransaction().rollback();

        assertThat(page.getContent()).hasSize(3);
        assertThat(page.getContent())
                .allMatch(crate -> Hibernate.isInitialized(crate.items()))
                .allMatch(crate -> Hibernate.isInitialized(crate.tags()))
                .allMatch(crate -> crate.items().size() == 2 && crate.tags().size() == 1);
        assertThat(Database.statements()).isEqualTo(4);
    }

    @Test
    void aRemovedRowStaysOutOfTheLoadedCollections() {
        entityManager.getTransaction().begin();
        Shelf shelf = new Shelf(1);
        shelf.getItems().add(new ShelfItem(1, "kept item", false));
        shelf.getItems().add(new ShelfItem(2, "removed item", true));
        entityManager.persist(shelf);
        entityManager.flush();
        entityManager.clear();

        Page<Shelf> page = repository(Shelf.class).findAll(specification(SHELVES, "include", "items,labels"), PageRequest.of(0, 5));
        entityManager.getTransaction().rollback();

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getItems()).extracting(ShelfItem::getName).containsExactly("kept item");
    }

    @Test
    void moreOwnersThanOneQueryHoldsAreLoadedInSeveralQueries() {
        entityManager.getTransaction().begin();
        for (int id = 1; id <= 1200; id++) {
            Shelf shelf = new Shelf(id);
            shelf.getItems().add(new ShelfItem(id, "item " + id, false));
            entityManager.persist(shelf);
        }
        entityManager.flush();
        entityManager.clear();
        Database.clearMeasures();

        List<Shelf> shelves = repository(Shelf.class).findAll(specification(SHELVES, "include", "items"));
        long statements = Database.statements();
        entityManager.getTransaction().rollback();

        assertThat(shelves).hasSize(1200).allMatch(shelf -> Hibernate.isInitialized(shelf.getItems()) && shelf.getItems().size() == 1);
        assertThat(statements).isEqualTo(4);
    }

    @Test
    void aCustomSortThatRunsItsOwnSelectDoesNotTakeTheLoadingOfThePage() {
        QueryDeclaration<Order, ?> declaration = QueryDeclaration.of(Jpa.model(Order.class))
                .sortables(Jpa.custom("busy", (JpaSortQuery<Order>) (root, cb, ascending) -> {
                    entityManager.createQuery("select count(o) from " + Order.class.getName() + " o", Long.class).getSingleResult();
                    return ascending ? cb.asc(root.get("id")) : cb.desc(root.get("id"));
                }))
                .includables(bind("details"))
                .build();

        Page<Order> page = orders.findAll(specification(declaration, "sort", "busy", "include", "details"), PageRequest.of(0, 5));

        assertThat(page.getContent()).hasSize(5).allMatch(order -> Hibernate.isInitialized(order.getDetails()));
    }

    @Test
    void moreCompositeIdentifiersThanOneQueryHoldsAreLoadedInSeveralQueries() {
        entityManager.getTransaction().begin();
        for (int slot = 1; slot <= 1100; slot++) {
            Crate crate = new Crate("south", slot);
            crate.items().add(new CrateItem(100000 + slot, "item " + slot));
            entityManager.persist(crate);
        }
        entityManager.flush();
        entityManager.clear();
        Database.clearMeasures();

        List<Crate> crates = repository(Crate.class).findAll(specification(CRATES, "include", "items"));
        long statements = Database.statements();
        entityManager.getTransaction().rollback();

        assertThat(crates).hasSize(1100).allMatch(crate -> Hibernate.isInitialized(crate.items()) && crate.items().size() == 1);
        assertThat(statements).isEqualTo(4);
    }

    @Test
    void aStreamedReadStillGetsTheCollections() {
        entityManager.getTransaction().begin();
        List<Order> streamed = orders.findBy(specification(Queries.ORDERS, "include", "details"), query -> query.stream().toList());
        entityManager.getTransaction().rollback();

        assertThat(streamed).hasSize(12).allMatch(order -> Hibernate.isInitialized(order.getDetails()));
    }

    @Test
    void aPageWithNoRowsLoadsNothingAndLeavesNothingBehind() {
        Page<Order> empty = orders.findAll(specification(Queries.ORDERS, "include", "details"), PageRequest.of(5, 5));
        entityManager.clear();

        Order one = orders.findById(1).orElseThrow();

        assertThat(empty.getContent()).isEmpty();
        assertThat(Hibernate.isInitialized(one.getDetails())).isFalse();
    }

    @Test
    void theSameCollectionAskedTwiceWaysIsLoadedOnce() {
        Page<Order> page = orders.findAll(specification(Queries.ORDERS, "include", "details,details_product"), PageRequest.of(0, 5));

        assertThat(page.getContent()).hasSize(5).allMatch(order -> Hibernate.isInitialized(order.getDetails()));
        assertThat(page.getContent().stream().flatMap(order -> order.getDetails().stream()))
                .allMatch(detail -> Hibernate.isInitialized(detail.getProduct()));
    }
}
