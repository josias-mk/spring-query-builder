package io.github.mkjosias.querybuilder.jpa.criteria;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.custom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.select.Selected;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;

class SelectableTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Order> ORDERS = UrlQuery.of(Jpa.model(Order.class))
            .selectables(
                    bind("id"),
                    bind("freight"),
                    bind("status"),
                    bind("order_date"),
                    bind("shipped_date"),
                    bind("tracking", "trackingId"),
                    bind("confirmed_at"))
            .filterables(
                    bind("status"),
                    bind("country", "customer.address.country"))
            .sortables(
                    bind("id"),
                    bind("freight"),
                    bind("company", "customer.companyName"),
                    custom("by_id_desc", (root, cb, ascending) -> ascending
                            ? cb.desc(root.get("id"))
                            : cb.asc(root.get("id"))))
            .includables(
                    bind("customer"),
                    bind("details"),
                    bind("employee"),
                    bind("manager", "employee.manager"))
            .selectables("customer",
                    bind("id"),
                    bind("company_name", "companyName"))
            .selectables("employee",
                    bind("last_name"),
                    bind("first_name"))
            .selectables("manager", bind("last_name"))
            .build();

    private List<Tuple> rows(String fields, int first, int max, String... others) {
        List<String> parameters = new ArrayList<>();
        if (fields != null) {
            parameters.add("fields");
            parameters.add(fields);
        }
        parameters.addAll(Arrays.asList(others));
        ParsedQuery<Order> query = read(ORDERS, parameters.toArray(String[]::new));
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        cq.select(cb.tuple(Translator.of(query).selections(root)))
                .where(Translator.of(query).filters().toPredicate(root, cq, cb))
                .orderBy(Translator.of(query).orders(root, cb));
        return entityManager.createQuery(cq).setFirstResult(first).setMaxResults(max).getResultList();
    }

    private List<Tuple> rows(String fields, String... others) {
        return rows(fields, 0, Integer.MAX_VALUE, others);
    }

    private List<Order> entities(String... others) {
        ParsedQuery<Order> query = read(ORDERS, others);
        return orders.findAll(Translator.of(query).filters(), Translator.of(query).sort());
    }

    private static List<Integer> ids(List<Tuple> rows) {
        return rows.stream().map(row -> row.get("id", Integer.class)).toList();
    }

    private static List<Integer> idsOf(List<Order> entities) {
        return entities.stream().map(Order::getId).toList();
    }

    @Test
    void onlyTheRequestedColumnsAreRead() {
        rows("id,freight");

        assertThat(Database.sql()).singleElement().satisfies(sql -> {
            assertThat(sql).contains("o1_0.id", "o1_0.freight");
            assertThat(sql).doesNotContain("status", "order_date", "shipped_date", "tracking_id", "confirmed_at", "employee_id");
        });
    }

    @Test
    void everyValueEqualsTheOneOfTheEntity() {
        List<Tuple> rows = rows("id,freight,status,order_date,shipped_date,tracking,confirmed_at", "sort", "id");
        List<Order> entities = entities("sort", "id");

        assertThat(rows).hasSameSizeAs(entities).hasSizeGreaterThan(1);
        for (int i = 0; i < rows.size(); i++) {
            Tuple row = rows.get(i);
            Order order = entities.get(i);
            assertThat(row.get("id")).isEqualTo(order.getId());
            assertThat(row.get("freight")).isEqualTo(order.getFreight());
            assertThat(row.get("status")).isEqualTo(order.getStatus());
            assertThat(row.get("order_date")).isEqualTo(order.getOrderDate());
            assertThat(row.get("shipped_date")).isEqualTo(order.getShippedDate());
            assertThat(row.get("tracking")).isEqualTo(order.getTrackingId());
            assertThat(row.get("confirmed_at")).isEqualTo(order.getConfirmedAt());
        }
    }

    @Test
    void aNullColumnStaysNull() {
        List<Tuple> rows = rows("id,shipped_date", "sort", "id");

        assertThat(rows).anyMatch(row -> row.get("shipped_date") == null);
        assertThat(rows).anyMatch(row -> row.get("shipped_date") != null);
    }

    @Test
    void theColumnsComeInTheOrderOfTheUrlAndCarryTheUrlName() {
        Tuple row = rows("freight,id,order_date").get(0);

        assertThat(row.getElements()).extracting(TupleElement::getAlias).containsExactly("freight", "id", "order_date");
    }

    @Test
    void aColumnAskedTwiceIsReadOnce() {
        Tuple row = rows("id,freight,id").get(0);

        assertThat(row.getElements()).extracting(TupleElement::getAlias).containsExactly("id", "freight");
    }

    @Test
    void aSortOnAColumnThatIsNotSelectedStillApplies() {
        assertThat(ids(rows("id", "sort", "-freight,id"))).isEqualTo(idsOf(entities("sort", "-freight,id")));
    }

    @Test
    void aFilterOnAColumnThatIsNotSelectedStillApplies() {
        List<Integer> expected = idsOf(entities("filter[status]", "NEW", "sort", "id"));

        assertThat(expected).isNotEmpty().hasSizeLessThan(entities().size());
        assertThat(ids(rows("id", "filter[status]", "NEW", "sort", "id"))).isEqualTo(expected);
    }

    @Test
    void aFilterThroughARelationStillApplies() {
        List<Integer> expected = idsOf(entities("filter[country]", "France", "sort", "id"));

        assertThat(expected).isNotEmpty().hasSizeLessThan(entities().size());
        assertThat(ids(rows("id", "filter[country]", "France", "sort", "id"))).isEqualTo(expected);
    }

    @Test
    void aSortThroughARelationStillApplies() {
        assertThat(ids(rows("id", "sort", "company,id"))).isEqualTo(idsOf(entities("sort", "company,id")));
    }

    @Test
    void aPageIsCutFromTheSameOrder() {
        List<Integer> all = idsOf(entities("sort", "-freight,id"));

        assertThat(ids(rows("id", 3, 3, "sort", "-freight,id"))).isEqualTo(all.subList(3, 6));
        assertThat(ids(rows("id", 0, 3, "sort", "-freight,id"))).isEqualTo(all.subList(0, 3));
    }

    @Test
    void aPagePastTheEndIsEmpty() {
        assertThat(rows("id", 1000, 3, "sort", "id")).isEmpty();
    }

    @Test
    void aSortOfYourOwnStillApplies() {
        List<Integer> ids = ids(rows("id", "sort", "by_id_desc"));

        assertThat(ids).hasSizeGreaterThan(1).isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Test
    void aSortOfYourOwnTakesItsPlaceInTheOrderOfTheUrl() {
        assertThat(ids(rows("id", "sort", "freight,by_id_desc"))).isEqualTo(idsOf(entities("sort", "freight")));
        assertThat(ids(rows("id", "sort", "by_id_desc,freight"))).isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Test
    void theRelationsAskedByIncludeAreNeitherJoinedNorDuplicated() {
        List<Tuple> rows = rows("id", "include", "customer,details", "sort", "id");

        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(sql).doesNotContain("join"));
        assertThat(rows).hasSameSizeAs(entities());
        assertThat(ids(rows)).doesNotHaveDuplicates();
    }

    @Test
    void anUnknownFieldIsRefusedWithTheDeclaredNames() {
        assertThatThrownBy(() -> rows("garbage"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: fields=garbage; allowed: confirmed_at, freight, id, order_date, shipped_date, status, tracking");
    }

    @Test
    void withoutFieldsEveryDeclaredColumnIsSelected() {
        ParsedQuery<Order> query = read(ORDERS);
        CriteriaQuery<Tuple> cq = entityManager.getCriteriaBuilder().createTupleQuery();

        assertThat(query.fields()).extracting(Selected::name)
                .containsExactly("id", "freight", "status", "order_date", "shipped_date", "tracking", "confirmed_at");
        assertThat(Translator.of(query).selections(cq.from(Order.class))).hasSize(7);
    }

    @Test
    void aQueryWithoutASortIsOrderedByThePrimaryKey() {
        ParsedQuery<Order> query = read(ORDERS);
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        Root<Order> root = cb.createTupleQuery().from(Order.class);

        assertThat(Translator.of(query).orders(root, cb)).singleElement().satisfies(order -> {
            assertThat(order.isAscending()).isTrue();
            assertThat(order.getExpression()).isEqualTo(root.get("id"));
        });
    }

    private static long joins(String sql) {
        return Arrays.stream(sql.split("\\s+")).filter("join"::equals).count();
    }

    private static List<String> aliases(Tuple row) {
        return row.getElements().stream().map(TupleElement::getAlias).toList();
    }

    @Test
    void theColumnsOfARelationAreReadInOneQueryWithOneJoin() {
        rows("id", "include", "customer", "fields[customer]", "id,company_name");

        assertThat(Database.sql()).singleElement().satisfies(sql -> {
            assertThat(sql).contains("o1_0.id", "c1_0.id", "c1_0.company_name");
            assertThat(sql).doesNotContain("contact_name", "postal_code", "freight", "employee_id");
            assertThat(joins(sql)).isEqualTo(1);
        });
    }

    @Test
    void theColumnsOfARelationCarryTheNameOfTheRelationAndFollowTheRoot() {
        Tuple row = rows("id,freight", "include", "customer", "fields[customer]", "company_name,id").get(0);

        assertThat(aliases(row)).containsExactly("id", "freight", "customer.company_name", "customer.id");
    }

    @Test
    void theValuesOfARelationEqualTheOnesOfTheEntity() {
        List<Tuple> rows = rows("id", "include", "customer", "fields[customer]", "id,company_name", "sort", "id");
        List<Order> entities = entities("include", "customer", "sort", "id");

        assertThat(rows).hasSameSizeAs(entities).hasSizeGreaterThan(1);
        for (int i = 0; i < rows.size(); i++) {
            assertThat(rows.get(i).get("customer.id")).isEqualTo(entities.get(i).getCustomer().getId());
            assertThat(rows.get(i).get("customer.company_name")).isEqualTo(entities.get(i).getCustomer().getCompanyName());
        }
    }

    @Test
    void theFieldsOfAnotherRelationAreReadToo() {
        List<Tuple> rows = rows("id", "include", "employee", "fields[employee]", "last_name,first_name", "sort", "id");
        List<Order> entities = entities("include", "employee", "sort", "id");

        for (int i = 0; i < rows.size(); i++) {
            var employee = entities.get(i).getEmployee();
            assertThat(rows.get(i).get("employee.last_name")).isEqualTo(employee == null ? null : employee.getLastName());
            assertThat(rows.get(i).get("employee.first_name")).isEqualTo(employee == null ? null : employee.getFirstName());
        }
        assertThat(rows).anyMatch(row -> row.get("employee.last_name") != null);
    }

    @Test
    void anOrderWithoutTheRelationGivesNullColumnsAndIsNotLost() {
        List<Order> withoutEmployee = entities("sort", "id").stream().filter(order -> order.getEmployee() == null).toList();

        List<Tuple> rows = rows("id", "include", "employee", "fields[employee]", "last_name", "sort", "id");

        assertThat(withoutEmployee).as("the test data has an order without employee").isNotEmpty();
        assertThat(rows).hasSameSizeAs(entities());
        assertThat(rows).filteredOn(row -> row.get("employee.last_name") == null).extracting(row -> row.get("id", Integer.class))
                .containsExactlyElementsOf(idsOf(withoutEmployee));
    }

    @Test
    void aRelationThroughSeveralLevelsIsJoinedLevelByLevel() {
        List<Tuple> rows = rows("id", "include", "manager", "fields[manager]", "last_name", "sort", "id");

        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(joins(sql)).isEqualTo(2));
        List<Order> entities = entities("include", "manager", "sort", "id");
        assertThat(rows).hasSameSizeAs(entities);
        for (int i = 0; i < rows.size(); i++) {
            var employee = entities.get(i).getEmployee();
            var manager = employee == null ? null : employee.getManager();
            assertThat(rows.get(i).get("manager.last_name")).isEqualTo(manager == null ? null : manager.getLastName());
        }
        assertThat(rows).anyMatch(row -> row.get("manager.last_name") == null);
        assertThat(rows).anyMatch(row -> row.get("manager.last_name") != null);
    }

    @Test
    void twoRelationsAtOnceAreReadInOneQuery() {
        Tuple row = rows("id", "include", "customer,manager", "fields[customer]", "company_name", "fields[manager]", "last_name")
                .get(0);

        assertThat(aliases(row)).containsExactlyInAnyOrder("id", "customer.company_name", "manager.last_name");
        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(joins(sql)).isEqualTo(3));
    }

    @Test
    void theFieldsOfARelationThatIsNotIncludedAreNotRead() {
        Tuple row = rows("id", "fields[customer]", "id,company_name").get(0);

        assertThat(aliases(row)).containsExactly("id");
        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(joins(sql)).isZero());
    }

    @Test
    void anIncludeWithoutFieldsForItsRelationAddsNoColumn() {
        Tuple row = rows("id", "include", "customer").get(0);

        assertThat(aliases(row)).containsExactly("id");
        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(joins(sql)).isZero());
    }

    @Test
    void withoutFieldsTheRootReadsAllItsDeclaredColumnsNextToTheRelation() {
        Tuple row = rows(null, "include", "customer", "fields[customer]", "id").get(0);

        assertThat(aliases(row)).containsExactly(
                "id", "freight", "status", "order_date", "shipped_date", "tracking", "confirmed_at", "customer.id");
    }

    @Test
    void aSortOnTheRelationThatIsReadReusesItsJoin() {
        List<Tuple> rows = rows("id", "include", "customer", "fields[customer]", "company_name", "sort", "company,id");

        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(joins(sql)).isEqualTo(1));
        assertThat(ids(rows)).isEqualTo(idsOf(entities("sort", "company,id")));
    }

    @Test
    void aFilterThroughTheRelationThatIsReadStillApplies() {
        List<Integer> expected = idsOf(entities("filter[country]", "France", "sort", "id"));

        List<Tuple> rows = rows("id", "include", "customer", "fields[customer]", "id", "filter[country]", "France", "sort", "id");

        assertThat(expected).isNotEmpty().hasSizeLessThan(entities().size());
        assertThat(ids(rows)).isEqualTo(expected);
    }

    @Test
    void aListThatIsIncludedBesideARelationIsNeitherJoinedNorDuplicated() {
        List<Tuple> rows = rows("id", "include", "customer,details", "fields[customer]", "id", "sort", "id");

        assertThat(Database.sql()).singleElement().satisfies(sql -> assertThat(joins(sql)).isEqualTo(1));
        assertThat(rows).hasSameSizeAs(entities());
        assertThat(ids(rows)).doesNotHaveDuplicates();
    }

    @Test
    void aPageKeepsTheColumnsOfTheRelation() {
        List<Tuple> rows = rows("id", 3, 3, "include", "customer", "fields[customer]", "company_name", "sort", "-freight,id");
        List<Order> entities = entities("include", "customer", "sort", "-freight,id");

        assertThat(rows).hasSize(3);
        for (int i = 0; i < 3; i++) {
            assertThat(rows.get(i).get("id")).isEqualTo(entities.get(i + 3).getId());
            assertThat(rows.get(i).get("customer.company_name")).isEqualTo(entities.get(i + 3).getCustomer().getCompanyName());
        }
    }

    @Test
    void anUnknownFieldOfARelationIsRefused() {
        assertThatThrownBy(() -> rows("id", "include", "customer", "fields[customer]", "garbage"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: fields[customer]=garbage; allowed: company_name, id");
    }

    @Test
    void aRelationThatIsNotDeclaredForFieldsIsRefused() {
        assertThatThrownBy(() -> rows("id", "include", "customer", "fields[details]", "quantity"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: fields[details]; allowed: customer, employee, manager");
    }
}
