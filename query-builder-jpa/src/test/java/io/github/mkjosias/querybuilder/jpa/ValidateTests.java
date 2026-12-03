package io.github.mkjosias.querybuilder.jpa;

import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.anyMatch;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.custom;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.includable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import io.github.mkjosias.querybuilder.jpa.utils.UnmappedFields;
import jakarta.persistence.metamodel.Metamodel;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

class ValidateTests extends IntegrationTestBase {

    private Metamodel metamodel() {
        return entityManager.getMetamodel();
    }

    private static JpaUrlQuery.Builder<UnmappedFields> fields() {
        return JpaUrlQuery.of(UnmappedFields.class);
    }

    @Test
    void everyDeclarationOfTheTestsMatchesTheMapping() {
        Queries.ORDERS.validate(metamodel());
        Queries.CUSTOMERS.validate(metamodel());
        Queries.EMPLOYEES.validate(metamodel());
        Queries.CATEGORIES.validate(metamodel());
        Queries.SUPPLIERS.validate(metamodel());
        Queries.PRODUCTS.validate(metamodel());
        Queries.PERISHABLES.validate(metamodel());
        Queries.ORDER_LINES.validate(metamodel());
    }

    @Test
    void validateReturnsTheDeclarationItself() {
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(bind("saved")).build();

        assertThat(declared.validate(metamodel())).isSameAs(declared);
    }

    @Test
    void aMappedFieldIsAccepted() {
        fields().filterable(bind("saved")).sortable(bind("saved")).selectable(bind("id")).build()
                .validate(metamodel());
    }

    @Test
    void aFieldOfTheClassThatIsNotMappedIsRefusedInAFilter() {
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(bind("note")).build();

        assertThatThrownBy(() -> declared.validate(metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter note: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aGetterWithoutAFieldIsRefused() {
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(bind("label")).build();

        assertThatThrownBy(() -> declared.validate(metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter label: 'label' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aSortAndAFieldAreCheckedToo() {
        JpaUrlQuery<UnmappedFields> sorted = fields().sortable(bind("by_note", "note")).build();
        JpaUrlQuery<UnmappedFields> selected = fields().selectable(bind("note")).build();

        assertThatThrownBy(() -> sorted.validate(metamodel()))
                .hasMessage("sort by_note: 'note' is not a mapped attribute of UnmappedFields");
        assertThatThrownBy(() -> selected.validate(metamodel()))
                .hasMessage("field note: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void theQueriesOfTheLibraryAreCheckedToo() {
        JpaUrlQuery<UnmappedFields> declared = fields()
                .filterable(anyMatch("search", contains("saved"), contains("note")))
                .build();

        assertThatThrownBy(() -> declared.validate(metamodel()))
                .hasMessage("filter search: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aConditionWrittenAsCodeIsNotCheckedBeforeTheQuery() {
        Specification<UnmappedFields> onNote = (root, query, cb) -> cb.equal(root.get("note"), "x");
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(custom("on_note", (String raw) -> onNote)).build();

        assertThat(declared.validate(metamodel())).isSameAs(declared);
    }

    @Test
    void aPathThroughRelationsAndAnEmbeddedObjectIsFollowedSegmentBySegment() {
        JpaUrlQuery<Order> declared = JpaUrlQuery.of(Order.class)
                .filterable(bind("city", "customer.address.city"))
                .sortable(bind("company", "customer.companyName"))
                .includable(bind("details_product", "details.product"))
                .build();

        declared.validate(metamodel());
    }

    @Test
    void theMessageNamesTheTypeThatLacksTheAttributeAndWhereItWasDeclared() {
        JpaUrlQuery<UnmappedFields> bad = fields().filterable(bind("x", "note")).build();

        assertThatThrownBy(() -> bad.validate(metamodel()))
                .hasMessage("filter x: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void theValuesAndTheValuesOfARelationAreChecked() {
        JpaUrlQuery<Order> declared = JpaUrlQuery.of(Order.class)
                .includable(
                        bind("details"),
                        includable.count("details_count", "details"),
                        includable.count("customer_orders", "customer.orders"))
                .includable("details", includable.count("product_details", "product.tags"))
                .build();

        declared.validate(metamodel());
    }
}
