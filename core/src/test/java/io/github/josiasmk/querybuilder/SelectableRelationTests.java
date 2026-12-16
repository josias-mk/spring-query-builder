package io.github.josiasmk.querybuilder;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.request.Parameters;
import io.github.josiasmk.querybuilder.select.Selected;
import io.github.josiasmk.querybuilder.select.SelectedRelation;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.core.PropertyReferenceException;

class SelectableRelationTests {

    private static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Order.class)
            .includables(
                    bind("customer"),
                    bind("customer_address", "customer.address"),
                    bind("employee"),
                    bind("details"))
            .selectables(
                    bind("id"),
                    bind("freight"))
            .selectables("customer",
                    bind("id"),
                    bind("company_name", "companyName"))
            .selectables("customer_address",
                    bind("city"),
                    bind("country"))
            .selectables("employee", bind("last_name"))
            .build();

    private static Parameters parameters(String... keysAndValues) {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            raw.put(keysAndValues[i], Arrays.asList(keysAndValues[i + 1]));
        }
        return Parameters.of(raw);
    }

    private static BaseQuery<Order> read(String... keysAndValues) {
        return ORDERS.read(parameters(keysAndValues));
    }

    @Test
    void theFieldsOfAnIncludedRelationAreRead() {
        BaseQuery<Order> parsed = read("include", "customer", "fields[customer]", "id,company_name");

        assertThat(parsed.relationFields()).containsExactly(new SelectedRelation(
                "customer", "customer", List.of(new Selected("id", "id"), new Selected("company_name", "companyName"))));
    }

    @Test
    void withoutFieldsTheRootReadsAllItsDeclaredFieldsNextToTheRelation() {
        BaseQuery<Order> parsed = read("include", "customer", "fields[customer]", "id");

        assertThat(parsed.fields()).containsExactly(new Selected("id", "id"), new Selected("freight", "freight"));
        assertThat(parsed.relationFields()).hasSize(1);
    }

    @Test
    void theFieldsOfTheRootAreKeptWhenTheyAreAsked() {
        BaseQuery<Order> parsed = read("include", "customer", "fields", "freight", "fields[customer]", "id");

        assertThat(parsed.fields()).containsExactly(new Selected("freight", "freight"));
        assertThat(parsed.relationFields()).hasSize(1);
    }

    @Test
    void theFieldsOfARelationThatIsNotIncludedAreCheckedAndLeftOut() {
        BaseQuery<Order> parsed = read("fields[customer]", "id");

        assertThat(parsed.relationFields()).isEmpty();
        assertThat(parsed.fields()).containsExactly(new Selected("id", "id"), new Selected("freight", "freight"));
        assertThatThrownBy(() -> read("fields[customer]", "garbage")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aRelationThroughSeveralLevelsReadsThePathOfItsInclude() {
        BaseQuery<Order> parsed = read("include", "customer_address", "fields[customer_address]", "city");

        assertThat(parsed.relationFields()).containsExactly(
                new SelectedRelation("customer_address", "customer.address", List.of(new Selected("city", "city"))));
    }

    @Test
    void severalRelationsAreReadTogether() {
        BaseQuery<Order> parsed = read(
                "include", "customer,employee", "fields[customer]", "id", "fields[employee]", "last_name");

        assertThat(parsed.relationFields()).extracting(SelectedRelation::relation)
                .containsExactlyInAnyOrder("customer", "employee");
    }

    @Test
    void onlyTheRelationsThatAreIncludedAreKept() {
        BaseQuery<Order> parsed = read(
                "include", "employee", "fields[customer]", "id", "fields[employee]", "last_name");

        assertThat(parsed.relationFields()).extracting(SelectedRelation::relation).containsExactly("employee");
    }

    @Test
    void theFieldsOfARelationAreDeduplicatedAndTrimmed() {
        BaseQuery<Order> parsed = read("include", "customer", "fields[customer]", " id , company_name,id ");

        assertThat(parsed.relationFields().get(0).fields()).extracting(Selected::name).containsExactly("id", "company_name");
    }

    @Test
    void noFieldsForARelationIsNotAnError() {
        BaseQuery<Order> parsed = read("include", "customer", "fields[customer]", "");

        assertThat(parsed.relationFields()).isEmpty();
        assertThat(parsed.fields()).containsExactly(new Selected("id", "id"), new Selected("freight", "freight"));
    }

    @Test
    void aRelationThatIsNotDeclaredIsRefusedWithTheDeclaredRelations() {
        assertThatThrownBy(() -> read("include", "customer", "fields[garbage]", "id"))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.parameter()).isEqualTo("fields[garbage]");
                    assertThat(e.getMessage())
                            .isEqualTo("undeclared parameter: fields[garbage]; allowed: customer, customer_address, employee");
                });
    }

    @Test
    void anUnknownFieldOfARelationIsRefusedWithTheFieldsOfThatRelation() {
        assertThatThrownBy(() -> read("include", "customer", "fields[customer]", "id,garbage"))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> {
                    assertThat(e.parameter()).isEqualTo("fields[customer]=garbage");
                    assertThat(e.getMessage())
                            .isEqualTo("undeclared parameter: fields[customer]=garbage; allowed: company_name, id");
                });
    }

    @Test
    void aFieldOfTheRootIsNotAFieldOfARelationAndTheOtherWayRound() {
        assertThatThrownBy(() -> read("include", "customer", "fields[customer]", "freight"))
                .isInstanceOf(UnknownParameterException.class);
        assertThatThrownBy(() -> read("fields", "company_name")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void ignoringUnknownRelationsDoesNotIgnoreUnknownFields() {
        QueryDeclaration<Order, ?> tolerant = QueryDeclaration.of(Order.class)
                .includables(bind("customer"))
                .selectables("customer", bind("id"))
                .ignoreUnknownFilters()
                .ignoreUnknownSorts()
                .ignoreUnknownIncludes()
                .build();

        assertThatThrownBy(() -> tolerant.read(parameters("include", "customer", "fields[customer]", "garbage")))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aDeclarationWithOnlyRelationFieldsDeclaresNoFieldForTheRoot() {
        QueryDeclaration<Order, ?> onlyRelations = QueryDeclaration.of(Order.class)
                .includables(bind("customer"))
                .selectables("customer", bind("id"))
                .build();

        assertThatThrownBy(() -> onlyRelations.read(parameters("fields", "id")))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: fields=id; allowed: none");
        BaseQuery<Order> parsed = onlyRelations.read(parameters("include", "customer", "fields[customer]", "id"));
        assertThat(parsed.fields()).isEmpty();
        assertThat(parsed.relationFields()).hasSize(1);
    }

    @Test
    void aDeclarationWithOnlyRootFieldsDeclaresNoRelation() {
        QueryDeclaration<Order, ?> onlyRoot = QueryDeclaration.of(Order.class)
                .includables(bind("customer"))
                .selectables(bind("id"))
                .build();

        assertThatThrownBy(() -> onlyRoot.read(parameters("include", "customer", "fields[customer]", "id")))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: fields[customer]; allowed: none");
    }

    @Test
    void aDeclarationWithoutAnySelectableLeavesFieldsAlone() {
        QueryDeclaration<Order, ?> none = QueryDeclaration.of(Order.class).includables(bind("customer")).build();
        BaseQuery<Order> parsed = none.read(parameters("include", "customer", "fields", "id", "fields[customer]", "id"));

        assertThat(parsed.fields()).isEmpty();
        assertThat(parsed.relationFields()).isEmpty();
    }

    @Test
    void aRelationCanBeDeclaredAfterItsFields() {
        QueryDeclaration<Order, ?> late = QueryDeclaration.of(Order.class)
                .selectables("customer", bind("id"))
                .includables(bind("customer"))
                .build();

        assertThat(late.read(parameters("include", "customer", "fields[customer]", "id")).relationFields()).hasSize(1);
    }

    @Test
    void theFieldsOfARelationCanBeDeclaredInSeveralCalls() {
        QueryDeclaration<Order, ?> split = QueryDeclaration.of(Order.class)
                .includables(bind("customer"))
                .selectables("customer", bind("id"))
                .selectables("customer", bind("company_name", "companyName"))
                .build();

        assertThat(split.read(parameters("include", "customer", "fields[customer]", "id,company_name"))
                        .relationFields().get(0).fields())
                .hasSize(2);
    }

    @Test
    void fieldsOfARelationThatIsNotIncludableAreRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables("customer", bind("id")).build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("fields of an undeclared relation: customer");
    }

    @Test
    void fieldsOfARelationToAListAreRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(bind("details"))
                        .selectables("details", bind("quantity"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("fields of a relation to a list: details");
    }

    @Test
    void aFieldOfARelationMustBeAnAttributeOfTheRelatedEntityItself() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(bind("customer"))
                        .selectables("customer", bind("city", "address.city"))
                        .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a column, not a path through a relation or an object: city");
    }

    @Test
    void aFieldThatDoesNotExistInTheRelatedEntityIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(bind("customer"))
                        .selectables("customer", bind("garbage"))
                        .build())
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void aFieldOfTheRootIsNotLookedUpInTheRelatedEntity() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(bind("customer"))
                        .selectables("customer", bind("freight"))
                        .build())
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void aFieldDeclaredTwiceForARelationIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class)
                        .includables(bind("customer"))
                        .selectables("customer", bind("id"), bind("id", "companyName"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("field declared twice: id");
    }

    @Test
    void anItemOfAnotherKindIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables("customer", (io.github.josiasmk.querybuilder.declaration.Selectable<?>) null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
