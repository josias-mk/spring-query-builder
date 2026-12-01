package io.github.mkjosias.querybuilder.jpa;

import static io.github.mkjosias.querybuilder.filter.FilterRules.anyMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.rule;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.spec;
import static io.github.mkjosias.querybuilder.jpa.JpaValueRules.count;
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
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(property("saved")).build();

        assertThat(declared.validate(metamodel())).isSameAs(declared);
    }

    @Test
    void aMappedFieldIsAccepted() {
        fields().filterable(property("saved")).sortable(property("saved")).selectable(property("id")).build()
                .validate(metamodel());
    }

    @Test
    void aFieldOfTheClassThatIsNotMappedIsRefusedInAFilter() {
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(property("note")).build();

        assertThatThrownBy(() -> declared.validate(metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter note: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aGetterWithoutAFieldIsRefused() {
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(property("label")).build();

        assertThatThrownBy(() -> declared.validate(metamodel()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter label: 'label' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aSortAndAFieldAreCheckedToo() {
        JpaUrlQuery<UnmappedFields> sorted = fields().sortable(property("by_note", "note")).build();
        JpaUrlQuery<UnmappedFields> selected = fields().selectable(property("note")).build();

        assertThatThrownBy(() -> sorted.validate(metamodel()))
                .hasMessage("sort by_note: 'note' is not a mapped attribute of UnmappedFields");
        assertThatThrownBy(() -> selected.validate(metamodel()))
                .hasMessage("field note: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void theRulesOfTheLibraryAreCheckedToo() {
        JpaUrlQuery<UnmappedFields> declared = fields()
                .filterable(rule("search", anyMatch(contains("saved"), contains("note"))))
                .build();

        assertThatThrownBy(() -> declared.validate(metamodel()))
                .hasMessage("filter search: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void aConditionWrittenAsCodeIsNotCheckedBeforeTheQuery() {
        Specification<UnmappedFields> onNote = (root, query, cb) -> cb.equal(root.get("note"), "x");
        JpaUrlQuery<UnmappedFields> declared = fields().filterable(rule("on_note", spec(onNote))).build();

        assertThat(declared.validate(metamodel())).isSameAs(declared);
    }

    @Test
    void aPathThroughRelationsAndAnEmbeddedObjectIsFollowedSegmentBySegment() {
        JpaUrlQuery<Order> declared = JpaUrlQuery.of(Order.class)
                .filterable(property("city", "customer.address.city"))
                .sortable(property("company", "customer.companyName"))
                .includable(property("details_product", "details.product"))
                .build();

        declared.validate(metamodel());
    }

    @Test
    void theMessageNamesTheTypeThatLacksTheAttributeAndWhereItWasDeclared() {
        JpaUrlQuery<UnmappedFields> bad = fields().filterable(property("x", "note")).build();

        assertThatThrownBy(() -> bad.validate(metamodel()))
                .hasMessage("filter x: 'note' is not a mapped attribute of UnmappedFields");
    }

    @Test
    void theValuesAndTheValuesOfARelationAreChecked() {
        JpaUrlQuery<Order> declared = JpaUrlQuery.of(Order.class)
                .includable(
                        property("details"),
                        rule("details_count", count("details")),
                        rule("customer_orders", count("customer.orders")))
                .includable("details", rule("product_details", count("product.tags")))
                .build();

        declared.validate(metamodel());
    }
}
