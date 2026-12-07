package io.github.josiasmk.querybuilder.jpa;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import com.example.northwind.product.Category;
import com.example.northwind.product.PerishableProduct;
import com.example.northwind.product.Product;
import com.example.northwind.product.Supplier;
import io.github.josiasmk.querybuilder.computed.ComputedRelation;
import io.github.josiasmk.querybuilder.include.Include;
import io.github.josiasmk.querybuilder.jpa.utils.Database;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.hibernate.Hibernate;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.jpa.domain.PredicateSpecification;

class ComputedValueTests extends IntegrationTestBase {

    private static final PredicateSpecification<OrderDetail> BIG_LINE =
            (line, cb) -> cb.greaterThanOrEqualTo(line.<Integer>get("quantity"), 10);
    private static final PredicateSpecification<Product> PERISHABLE =
            (product, cb) -> cb.equal(product.type(), PerishableProduct.class);
    private static final JpaComputedQuery<Order> STATE = (order, context) -> context.builder().<String>selectCase()
            .when(context.builder().isNull(order.get("shippedDate")), "open")
            .otherwise("shipped");

    private static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Jpa.model(Order.class))
            .filterables(bind("product", "details.product.name"))
            .sortables(bind("id"), bind("order_date"))
            .includables(
                    bind("customer"),
                    bind("details"),
                    includable.count("details_count", "details"),
                    includable.sum("quantity_total", "details.quantity"),
                    includable.min("min_price", "details.unitPrice"),
                    includable.max("max_price", "details.unitPrice"),
                    includable.avg("avg_price", "details.unitPrice"),
                    includable.exists("has_big_line", "details").where(BIG_LINE),
                    includable.count("big_lines", "details").where(BIG_LINE),
                    includable.custom("state", STATE))
            .includables("details", includable.max("product_price", "product.unitPrice"))
            .build();

    private static final QueryDeclaration<Customer, ?> CUSTOMERS = QueryDeclaration.of(Jpa.model(Customer.class))
            .includables(
                    bind("orders"),
                    includable.count("orders_count", "orders"),
                    includable.max("last_order", "orders.orderDate"),
                    includable.sum("quantity_total", "orders.details.quantity"),
                    includable.count("lines_count", "orders.details"))
            .includables("orders",
                    includable.count("details_count", "details"),
                    includable.sum("quantity_total", "details.quantity"),
                    includable.max("max_price", "details.unitPrice"),
                    includable.avg("avg_price", "details.unitPrice"),
                    includable.exists("has_big_line", "details").where(BIG_LINE))
            .build();

    private static final QueryDeclaration<Employee, ?> EMPLOYEES = QueryDeclaration.of(Jpa.model(Employee.class))
            .includables(
                    bind("subordinates"),
                    includable.count("subordinates_count", "subordinates"),
                    includable.count("territories_count", "territories"),
                    includable.count("orders_count", "orders"),
                    includable.sum("team_quantity", "subordinates.orders.details.quantity"),
                    includable.max("team_last_order", "subordinates.orders.orderDate"))
            .build();

    private static final QueryDeclaration<Product, ?> PRODUCTS = QueryDeclaration.of(Jpa.model(Product.class))
            .includables(includable.count("tags_count", "tags"), includable.min("first_tag", "tags"))
            .build();

    private static final QueryDeclaration<Supplier, ?> SUPPLIERS = QueryDeclaration.of(Jpa.model(Supplier.class))
            .includables(includable.count("certifications_count", "certifications"))
            .build();

    private static final QueryDeclaration<Category, ?> CATEGORIES = QueryDeclaration.of(Jpa.model(Category.class))
            .includables(
                    includable.count("products_count", "products"),
                    includable.count("perishable_count", "products").where(PERISHABLE),
                    includable.exists("has_perishable", "products").where(PERISHABLE))
            .build();

    private static boolean same(Object a, Object b) {
        if (a == null || b == null) {
            return a == null && b == null;
        }
        if (a instanceof Number && b instanceof Number) {
            return Math.abs(((Number) a).doubleValue() - ((Number) b).doubleValue()) < 1e-6;
        }
        return Objects.equals(a, b);
    }

    private Map<Integer, Object[]> linesOfEachOrder() {
        Map<Integer, Object[]> expected = new HashMap<>();
        for (Object[] row : entityManager
                .createQuery("select o.id, count(d.quantity), sum(d.quantity), min(d.unitPrice), max(d.unitPrice), avg(d.unitPrice),"
                        + " sum(case when d.quantity >= 10 then 1 else 0 end) from Order o left join o.details d group by o.id", Object[].class)
                .getResultList()) {
            expected.put((Integer) row[0], row);
        }
        return expected;
    }

    private List<Tuple> orderRows(BaseQuery<Order> query) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(root.get("id").alias("id"));
        selections.addAll(Translator.of(query).computedSelections(root, cq, cb));
        cq.select(cb.tuple(selections)).where(Translator.of(query).filters().toPredicate(root, cq, cb)).orderBy(cb.asc(root.get("id")));
        return entityManager.createQuery(cq).getResultList();
    }

    private <T> List<Tuple> rootRows(QueryDeclaration<T, ?> declaration, Class<T> type, String include) {
        BaseQuery<T> query = read(declaration, "include", include);
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<T> root = cq.from(type);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(root.alias("entity"));
        selections.addAll(Translator.of(query).computedSelections(root, cq, cb));
        cq.select(cb.tuple(selections));
        return entityManager.createQuery(cq).getResultList();
    }

    @Test
    void theSixFunctionsAreTheSameAsTheirSqlCounterpartOnEveryOrder() {
        BaseQuery<Order> query =
                read(ORDERS, "include", "details_count,quantity_total,min_price,max_price,avg_price,has_big_line,big_lines");
        Map<Integer, Object[]> expected = linesOfEachOrder();

        List<Tuple> rows = orderRows(query);

        assertThat(rows).hasSize(12);
        for (Tuple row : rows) {
            Object[] e = expected.get(row.get("id", Integer.class));
            assertThat(same(row.get("details_count"), e[1])).as("count of %s", e[0]).isTrue();
            assertThat(same(row.get("quantity_total"), e[2])).as("sum of %s", e[0]).isTrue();
            assertThat(same(row.get("min_price"), e[3])).as("min of %s", e[0]).isTrue();
            assertThat(same(row.get("max_price"), e[4])).as("max of %s", e[0]).isTrue();
            assertThat(same(row.get("avg_price"), e[5])).as("avg of %s", e[0]).isTrue();
            assertThat(same(row.get("big_lines"), e[6])).as("big lines of %s", e[0]).isTrue();
            assertThat(row.get("has_big_line", Boolean.class)).as("exists for %s", e[0]).isEqualTo(((Number) e[6]).longValue() > 0);
        }
    }

    @Test
    void knownValuesOfTheFirstOrders() {
        BaseQuery<Order> query = read(ORDERS, "include", "details_count,quantity_total,min_price,max_price,avg_price");

        Tuple first = orderRows(query).get(0);

        assertThat(first.get("id", Integer.class)).isEqualTo(1);
        assertThat(first.get("details_count", Long.class)).isEqualTo(2L);
        assertThat(first.get("quantity_total", Long.class)).isEqualTo(14L);
        assertThat(first.get("min_price", BigDecimal.class)).isEqualByComparingTo("18.00");
        assertThat(first.get("max_price", BigDecimal.class)).isEqualByComparingTo("31.00");
        assertThat(first.get("avg_price", Double.class)).isEqualTo(24.5);
    }

    @Test
    void theConditionRestrictsTheRowsCountedAndOnlyThose() {
        BaseQuery<Order> query = read(ORDERS, "include", "details_count,big_lines,has_big_line");

        List<Tuple> rows = orderRows(query);

        assertThat(rows).extracting(row -> row.get("has_big_line", Boolean.class)).contains(true, false);
        assertThat(rows).anySatisfy(row -> assertThat(row.get("big_lines", Long.class)).isLessThan(row.get("details_count", Long.class)));
    }

    @Test
    void theConditionOfAQueryDoesNotChangeTheQueryItWasBuiltFrom() {
        JpaAggregate<Order> everything = includable.count("all", "details");
        JpaAggregate<Order> onlyBig = new JpaAggregate<>("big", everything.query().where(BIG_LINE));
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Jpa.model(Order.class))
                .includables(everything, onlyBig)
                .build();

        List<Tuple> rows = orderRows(read(query, "include", "all,big"));

        assertThat(rows).anySatisfy(row -> assertThat(row.get("all", Long.class)).isNotEqualTo(row.get("big", Long.class)));
    }

    @Test
    void aQueryOfYourOwnReturnsAnyExpression() {
        BaseQuery<Order> query = read(ORDERS, "include", "state");

        List<Tuple> rows = orderRows(query);

        assertThat(rows).extracting(row -> row.get("state", String.class)).containsOnly("open", "shipped");
        for (Tuple row : rows) {
            Order order = entityManager.find(Order.class, row.get("id", Integer.class));
            assertThat(row.get("state", String.class)).isEqualTo(order.getShippedDate() == null ? "open" : "shipped");
        }
    }

    @Test
    void anOrderWithoutAnyLineHasZeroAndNullValues() {
        entityManager.getTransaction().begin();
        try {
            entityManager.createNativeQuery("insert into orders (id, customer_id, status, order_date) select 9001, customer_id, status, order_date from orders where id = 1")
                    .executeUpdate();
            entityManager.clear();
            BaseQuery<Order> query = read(ORDERS, "include", "details_count,quantity_total,min_price,max_price,avg_price,has_big_line,big_lines");

            Tuple empty = orderRows(query).stream().filter(row -> row.get("id", Integer.class) == 9001).findFirst().orElseThrow();

            assertThat(empty.get("details_count", Long.class)).isZero();
            assertThat(empty.get("big_lines", Long.class)).isZero();
            assertThat(empty.get("has_big_line", Boolean.class)).isFalse();
            assertThat(empty.get("quantity_total")).isNull();
            assertThat(empty.get("min_price")).isNull();
            assertThat(empty.get("max_price")).isNull();
            assertThat(empty.get("avg_price")).isNull();
        } finally {
            entityManager.getTransaction().rollback();
        }
    }

    @Test
    void aValueIsAskedLikeAnIncludeAndLoadsNothing() {
        BaseQuery<Order> query = read(ORDERS, "include", "details_count");

        List<Order> result = orders.findAll(Translator.of(query).filters(), Translator.of(query).sort());

        assertThat(result).hasSize(12);
        assertThat(result).noneMatch(order -> Hibernate.isInitialized(order.getDetails()));
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void aValueAskedWithARelationKeepsBothInTheReadQuery() {
        BaseQuery<Order> query = read(ORDERS, "include", "details,details_count");

        assertThat(query.includes()).extracting(Include::name).containsExactly("details");
        assertThat(query.computed()).hasSize(1);
    }

    @Test
    void aPathThroughTwoListsAndAThirdRelation() {
        List<Tuple> rows = rootRows(CUSTOMERS, Customer.class, "orders_count,last_order,quantity_total,lines_count");

        assertThat(rows).hasSize(5);
        for (Tuple row : rows) {
            Customer customer = row.get("entity", Customer.class);
            Object[] expected = entityManager
                    .createQuery("select count(distinct o.id), max(o.orderDate), sum(d.quantity), count(d.quantity) from Customer c"
                            + " left join c.orders o left join o.details d where c = :c", Object[].class)
                    .setParameter("c", customer)
                    .getSingleResult();
            assertThat(same(row.get("orders_count"), expected[0])).as(customer.getId()).isTrue();
            assertThat(same(row.get("last_order"), expected[1])).as(customer.getId()).isTrue();
            assertThat(same(row.get("quantity_total"), expected[2])).as(customer.getId()).isTrue();
            assertThat(same(row.get("lines_count"), expected[3])).as(customer.getId()).isTrue();
        }
    }

    @Test
    void aPathThroughFourRelationsEndingOnAColumn() {
        List<Tuple> rows = rootRows(EMPLOYEES, Employee.class, "team_quantity,team_last_order");

        assertThat(rows).hasSize(5);
        for (Tuple row : rows) {
            Employee employee = row.get("entity", Employee.class);
            Object[] expected = entityManager
                    .createQuery("select sum(d.quantity), max(o.orderDate) from Employee s left join s.orders o left join o.details d where s.manager = :e", Object[].class)
                    .setParameter("e", employee)
                    .getSingleResult();
            assertThat(same(row.get("team_quantity"), expected[0])).as(employee.getLastName()).isTrue();
            assertThat(same(row.get("team_last_order"), expected[1])).as(employee.getLastName()).isTrue();
        }
        assertThat(rows).anySatisfy(row -> assertThat(row.get("team_quantity")).isNull());
        assertThat(rows).anySatisfy(row -> assertThat(row.get("team_quantity")).isNotNull());
    }

    @Test
    void aManyToManyRelationAndARelationToTheSameEntity() {
        List<Tuple> rows = rootRows(EMPLOYEES, Employee.class, "subordinates_count,territories_count,orders_count");

        for (Tuple row : rows) {
            Employee employee = row.get("entity", Employee.class);
            assertThat(row.get("subordinates_count", Long.class)).isEqualTo((long) employee.getSubordinates().size());
            assertThat(row.get("territories_count", Long.class)).isEqualTo((long) employee.getTerritories().size());
            assertThat(row.get("orders_count", Long.class)).isEqualTo((long) employee.getOrders().size());
        }
        assertThat(rows).anySatisfy(row -> assertThat(row.get("territories_count", Long.class)).isGreaterThan(1L));
    }

    @Test
    void aCollectionOfElementsIsCountedAndItsSmallestElementRead() {
        List<Tuple> products = rootRows(PRODUCTS, Product.class, "tags_count,first_tag");
        List<Tuple> suppliers = rootRows(SUPPLIERS, Supplier.class, "certifications_count");

        assertThat(products).hasSize(8);
        for (Tuple row : products) {
            Product product = row.get("entity", Product.class);
            assertThat(row.get("tags_count", Long.class)).isEqualTo((long) product.getTags().size());
            assertThat(row.get("first_tag", String.class))
                    .isEqualTo(product.getTags().stream().min(String::compareTo).orElse(null));
        }
        for (Tuple row : suppliers) {
            assertThat(row.get("certifications_count", Long.class))
                    .isEqualTo((long) row.get("entity", Supplier.class).getCertifications().size());
        }
    }

    @Test
    void theConditionCanTestTheKindOfAnEntityOfAnInheritanceTree() {
        List<Tuple> rows = rootRows(CATEGORIES, Category.class, "products_count,perishable_count,has_perishable");

        assertThat(rows).hasSize(3);
        for (Tuple row : rows) {
            Category category = row.get("entity", Category.class);
            long all = entityManager.createQuery("select count(p) from Product p where p.category = :c", Long.class)
                    .setParameter("c", category).getSingleResult();
            long perishable = entityManager.createQuery("select count(p) from PerishableProduct p where p.category = :c", Long.class)
                    .setParameter("c", category).getSingleResult();
            assertThat(row.get("products_count", Long.class)).isEqualTo(all);
            assertThat(row.get("perishable_count", Long.class)).isEqualTo(perishable);
            assertThat(row.get("has_perishable", Boolean.class)).isEqualTo(perishable > 0);
        }
        assertThat(rows).anySatisfy(row -> assertThat(row.get("perishable_count", Long.class)).isPositive());
    }

    @Test
    void theValuesOfAnIncludedListAreReadInASecondQueryForTheParentsOfThePage() {
        BaseQuery<Customer> query = read(CUSTOMERS,
                "include", "orders,orders.details_count,orders.quantity_total,orders.max_price,orders.avg_price,orders.has_big_line");
        ComputedRelation relation = query.computedRelations().get(0);
        List<Customer> parents = customers.findAll(Translator.of(query).filters(), Translator.of(query).sort()).subList(0, 3);
        Database.clearMeasures();

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> child = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(child.get("id").alias("id"));
        selections.addAll(Translator.of(query).computedSelections(relation, child, cq, cb));
        cq.select(cb.tuple(selections)).where(child.get("customer").in(parents));
        List<Tuple> rows = entityManager.createQuery(cq).getResultList();
        long statements = Database.statements();

        Map<Integer, Object[]> expected = linesOfEachOrder();
        assertThat(statements).isEqualTo(1);
        assertThat(rows).isNotEmpty();
        assertThat(relation.relation()).isEqualTo("orders");
        for (Tuple row : rows) {
            Object[] e = expected.get(row.get("id", Integer.class));
            assertThat(same(row.get("details_count"), e[1])).isTrue();
            assertThat(same(row.get("quantity_total"), e[2])).isTrue();
            assertThat(same(row.get("max_price"), e[4])).isTrue();
            assertThat(same(row.get("avg_price"), e[5])).isTrue();
            assertThat(row.get("has_big_line", Boolean.class)).isEqualTo(((Number) e[6]).longValue() > 0);
        }
    }

    @Test
    void theValuesOfARelationWithoutAnyParentAreReadWithoutError() {
        BaseQuery<Customer> query = read(CUSTOMERS, "include", "orders,orders.details_count");
        ComputedRelation relation = query.computedRelations().get(0);

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> child = cq.from(Order.class);
        cq.select(cb.tuple(Translator.of(query).computedSelections(relation, child, cq, cb))).where(child.get("customer").in(List.<Customer>of()));

        assertThat(entityManager.createQuery(cq).getResultList()).isEmpty();
    }

    @Test
    void aValueOfARelationIsIgnoredWhenTheRelationIsNotIncluded() {
        BaseQuery<Customer> query = read(CUSTOMERS, "include", "orders.details_count");

        assertThat(query.computedRelations()).isEmpty();
    }

    @Test
    void aValueOfTheItemsOfAListCanGoThroughASingleRelationOfEachItem() {
        BaseQuery<Order> query = read(ORDERS, "include", "details,details.product_price");
        ComputedRelation relation = query.computedRelations().get(0);

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<OrderDetail> child = cq.from(OrderDetail.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(child.alias("line"));
        selections.addAll(Translator.of(query).computedSelections(relation, child, cq, cb));
        cq.select(cb.tuple(selections));

        List<Tuple> rows = entityManager.createQuery(cq).getResultList();
        assertThat(rows).hasSize(24);
        for (Tuple row : rows) {
            assertThat(row.get("product_price", BigDecimal.class))
                    .isEqualByComparingTo(row.get("line", OrderDetail.class).getProduct().getUnitPrice());
        }
    }

    @Test
    void theLowestPriceOfEachOrderOfACustomer() {
        QueryDeclaration<Customer, ?> declared = QueryDeclaration.of(Jpa.model(Customer.class))
                .includables(bind("orders"))
                .includables("orders", includable.min("lowest_price", "details.unitPrice"))
                .build();
        BaseQuery<Customer> query = read(declared, "include", "orders,orders.lowest_price");
        ComputedRelation relation = query.computedRelations().get(0);

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> order = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(order.get("id").alias("id"));
        selections.addAll(Translator.of(query).computedSelections(relation, order, cq, cb));
        cq.select(cb.tuple(selections))
                .where(cb.equal(order.get("customer").get("id"), "ALFKI"))
                .orderBy(cb.asc(order.get("id")));

        List<Tuple> rows = entityManager.createQuery(cq).getResultList();
        assertThat(rows).extracting(row -> row.get("id", Integer.class)).containsExactly(1, 2, 11);
        assertThat(rows).extracting(row -> row.get("lowest_price", BigDecimal.class))
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("18.00"), new BigDecimal("6.00"), new BigDecimal("10.00"));
    }

    @Test
    void aFilterThroughAListKeepsOneRowPerEntityWhenAValueIsRead() {
        BaseQuery<Order> query = read(ORDERS, "filter[product][some]", "Chai", "include", "details_count");

        List<Tuple> rows = orderRows(query);

        long expected = entityManager.createQuery("select count(distinct d.order.id) from OrderDetail d where d.product.name = 'Chai'", Long.class)
                .getSingleResult();
        assertThat(rows).hasSize((int) expected);
        assertThat(rows).extracting(row -> row.get("id", Integer.class)).doesNotHaveDuplicates();
    }

    @Test
    void aPageKeepsItsSizeAndItsValues() {
        BaseQuery<Order> query = read(ORDERS, "include", "details_count", "sort", "-order_date");
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(root.get("id").alias("id"));
        selections.addAll(Translator.of(query).computedSelections(root, cq, cb));
        cq.select(cb.tuple(selections)).where(Translator.of(query).filters().toPredicate(root, cq, cb)).orderBy(Translator.of(query).orders(root, cb));

        List<Tuple> page = entityManager.createQuery(cq).setFirstResult(2).setMaxResults(3).getResultList();

        Map<Integer, Object[]> expected = linesOfEachOrder();
        assertThat(page).hasSize(3);
        for (Tuple row : page) {
            assertThat(same(row.get("details_count"), expected.get(row.get("id", Integer.class))[1])).isTrue();
        }
    }

    @Test
    void anOrderCanBeAskedByAValue() {
        BaseQuery<Order> query = read(ORDERS, "include", "details_count");
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        Selection<?> count = Translator.of(query).computedSelections(root, cq, cb).get(0);
        cq.select(cb.tuple(root.get("id").alias("id"), count)).orderBy(cb.desc((Expression<?>) count), cb.asc(root.get("id")));

        List<Tuple> rows = entityManager.createQuery(cq).getResultList();

        List<Long> counts = rows.stream().map(row -> row.get("details_count", Long.class)).toList();
        assertThat(counts).isSortedAccordingTo((a, b) -> Long.compare(b, a));
        assertThat(counts.get(0)).isEqualTo(3L);
    }

    @Test
    void aSessionFilterOnTheCollectionRestrictsTheValue() {
        entityManager.unwrap(Session.class).enableFilter("minQuantity").setParameter("min", 10);
        BaseQuery<Order> query = read(ORDERS, "include", "details_count,quantity_total");

        Tuple first = orderRows(query).get(0);

        assertThat(first.get("id", Integer.class)).isEqualTo(1);
        assertThat(first.get("details_count", Long.class)).isEqualTo(1L);
        assertThat(first.get("quantity_total", Long.class)).isEqualTo(12L);
    }

    @Test
    void aPathThatDoesNotExistIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(includable.count("n", "detials")).build())
                .isInstanceOf(PropertyReferenceException.class)
                .hasMessageContaining("No property 'detials' found for type 'Order'");
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class))
                        .includables(bind("details"))
                        .includables("details", includable.sum("n", "quantiti"))
                        .build())
                .isInstanceOf(PropertyReferenceException.class)
                .hasMessageContaining("No property 'quantiti' found for type 'OrderDetail'");
    }

    @Test
    void aSumOrAMinimumNeedsAnAttributeAndASumANumber() {
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(includable.sum("n", "details")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("sum needs an attribute, not a relation: details");
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(includable.max("n", "customer")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("max needs an attribute, not a relation: customer");
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(includable.sum("n", "customer.companyName")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("sum needs a number: customer.companyName");
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(includable.avg("n", "customer.orders.orderDate")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("avg needs a number: customer.orders.orderDate");
    }

    @Test
    void aMinimumOfATextThroughASingleRelationIsAccepted() {
        QueryDeclaration<Order, ?> query = QueryDeclaration.of(Jpa.model(Order.class))
                .includables(includable.min("first_company", "customer.companyName"))
                .build();

        List<Tuple> rows = orderRows(read(query, "include", "first_company"));

        assertThat(rows).hasSize(12);
        for (Tuple row : rows) {
            Order order = entityManager.find(Order.class, row.get("id", Integer.class));
            assertThat(row.get("first_company", String.class)).isEqualTo(order.getCustomer().getCompanyName());
        }
    }

    @Test
    void aFunctionOnAnAttributeOfTheRowItselfIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(includable.max("n", "orderDate")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("max needs a path through a relation: orderDate");
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(includable.count("n", "freight")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("count needs a path through a relation: freight");
    }

    @Test
    void anIncludeThatEndsOnAnAttributeIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).includables(bind("name", "customer.companyName")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("an include must be a relation: name");
    }

    @Test
    void anUnknownValueListsEverythingTheDeclarationAllows() {
        assertThatThrownBy(() -> read(CUSTOMERS, "include", "nope"))
                .hasMessageContaining("allowed: last_order, lines_count, orders, orders.avg_price, orders.details_count");
    }
}
