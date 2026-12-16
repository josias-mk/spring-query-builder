package io.github.josiasmk.querybuilder.jpa;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;
import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;
import static io.github.josiasmk.querybuilder.jpa.Jpa.includable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.customer.Customer;
import com.example.northwind.order.Order;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.josiasmk.querybuilder.jpa.utils.Queries;
import io.github.josiasmk.querybuilder.jpa.utils.UnmappedFields;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.Metamodel;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

class ValidateTests extends IntegrationTestBase {

    private Metamodel metamodel() {
        return entityManager.getMetamodel();
    }

    private static QueryDeclaration.Builder<UnmappedFields, ?, JpaPathModel<UnmappedFields>> fields() {
        return QueryDeclaration.of(Jpa.model(UnmappedFields.class));
    }

    @Test
    void everyDeclarationOfTheTestsMatchesTheMapping() {
        Jpa.validate(Queries.ORDERS, metamodel());
        Jpa.validate(Queries.CUSTOMERS, metamodel());
        Jpa.validate(Queries.EMPLOYEES, metamodel());
        Jpa.validate(Queries.CATEGORIES, metamodel());
        Jpa.validate(Queries.SUPPLIERS, metamodel());
        Jpa.validate(Queries.PRODUCTS, metamodel());
        Jpa.validate(Queries.PERISHABLES, metamodel());
        Jpa.validate(Queries.ORDER_LINES, metamodel());
    }

    @Test
    void validateReturnsTheDeclarationItself() {
        QueryDeclaration<UnmappedFields, ?> declared = fields().filterables(bind("saved")).build();

        assertThat(Jpa.validate(declared, metamodel())).isSameAs(declared);
    }

    @Test
    void aColumnOfAnEmbeddedObjectIsSelected() {
        QueryDeclaration<Customer, ?> declaration = Jpa.validate(QueryDeclaration.of(Jpa.model(Customer.class))
                .selectables(bind("id"), bind("country", "address.country"))
                .build(), metamodel());
        BaseQuery<Customer> query = declaration.read(Map.of("fields", List.of("id,country")));
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Customer> root = cq.from(Customer.class);
        cq.select(cb.tuple(Translator.of(query).selections(root)));

        Map<Object, Object> countries = entityManager.createQuery(cq).getResultList().stream()
                .collect(Collectors.toMap(row -> row.get("id"), row -> row.get("country")));

        assertThat(countries).containsExactlyInAnyOrderEntriesOf(Map.of(
                "ALFKI", "Germany", "BONAP", "France", "ERNSH", "Austria", "FRUIT", "France", "HANAR", "Brazil"));
    }

    @Test
    void aColumnOfARelationIsRefusedInFields() {
        assertThatThrownBy(() -> QueryDeclaration.of(Jpa.model(Order.class)).selectables(bind("company", "customer.companyName")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a column, not a path through a relation or an object: company");
    }

    @Test
    void aFieldThatIsNotAColumnIsRefused() {
        assertThatThrownBy(() -> Jpa.validate(QueryDeclaration.of(Jpa.model(Order.class)).selectables(bind("customer")).build(), metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("field customer: 'customer' is not a column");
        assertThatThrownBy(() -> Jpa.validate(QueryDeclaration.of(Jpa.model(Customer.class)).selectables(bind("address")).build(), metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("field address: 'address' is not a column");
        assertThatThrownBy(() -> Jpa.validate(QueryDeclaration.of(Jpa.model(Order.class))
                        .includables(bind("customer"))
                        .selectables("customer", bind("address"))
                        .build(), metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("field customer.address: 'address' is not a column");
    }

    @Test
    void aMappedFieldIsAccepted() {
        Jpa.validate(fields().filterables(bind("saved")).sortables(bind("saved")).selectables(bind("id")).build(), metamodel());
    }

    @Test
    void aFieldOfTheClassThatIsNotMappedIsRefusedInAFilter() {
        QueryDeclaration<UnmappedFields, ?> declared = fields().filterables(bind("note")).build();

        assertThatThrownBy(() -> Jpa.validate(declared, metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter note: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aGetterWithoutAFieldIsRefused() {
        QueryDeclaration<UnmappedFields, ?> declared = fields().filterables(bind("label")).build();

        assertThatThrownBy(() -> Jpa.validate(declared, metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter label: 'label' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aSortAndAFieldAreCheckedToo() {
        QueryDeclaration<UnmappedFields, ?> sorted = fields().sortables(bind("by_note", "note")).build();
        QueryDeclaration<UnmappedFields, ?> selected = fields().selectables(bind("note")).build();

        assertThatThrownBy(() -> Jpa.validate(sorted, metamodel()))
                .hasMessage("sort by_note: 'note' is not a mapped attribute of UnmappedFields");
        assertThatThrownBy(() -> Jpa.validate(selected, metamodel()))
                .hasMessage("field note: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void theQueriesOfTheLibraryAreCheckedToo() {
        QueryDeclaration<UnmappedFields, ?> declared = fields()
                .filterables(anyMatch("search", contains("saved"), contains("note")))
                .build();

        assertThatThrownBy(() -> Jpa.validate(declared, metamodel()))
                .hasMessage("filter search: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aConditionWrittenAsCodeIsNotCheckedBeforeTheQuery() {
        Specification<UnmappedFields> onNote = (root, query, cb) -> cb.equal(root.get("note"), "x");
        QueryDeclaration<UnmappedFields, ?> declared = fields().filterables(custom("on_note", (String raw) -> onNote)).build();

        assertThat(Jpa.validate(declared, metamodel())).isSameAs(declared);
    }

    @Test
    void aPathThroughRelationsAndAnEmbeddedObjectIsFollowedSegmentBySegment() {
        QueryDeclaration<Order, ?> declared = QueryDeclaration.of(Jpa.model(Order.class))
                .filterables(bind("city", "customer.address.city"))
                .sortables(bind("company", "customer.companyName"))
                .includables(bind("details_product", "details.product"))
                .build();

        Jpa.validate(declared, metamodel());
    }

    @Test
    void theMessageNamesTheTypeThatLacksTheAttributeAndWhereItWasDeclared() {
        QueryDeclaration<UnmappedFields, ?> bad = fields().filterables(bind("x", "note")).build();

        assertThatThrownBy(() -> Jpa.validate(bad, metamodel()))
                .hasMessage("filter x: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void theValuesAndTheValuesOfARelationAreChecked() {
        QueryDeclaration<Order, ?> declared = QueryDeclaration.of(Jpa.model(Order.class))
                .includables(
                        bind("details"),
                        includable.count("details_count", "details"),
                        includable.count("customer_orders", "customer.orders"))
                .includables("details", includable.count("product_details", "product.tags"))
                .build();

        Jpa.validate(declared, metamodel());
    }
}
