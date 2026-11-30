package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.entry.Entries.property;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.entry.CustomIncludeEntry;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import io.github.mkjosias.querybuilder.select.Selected;
import io.github.mkjosias.querybuilder.select.SelectedRelation;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.core.PropertyReferenceException;

class SelectableRelationTests {

    private static final UrlQuery<Order> ORDERS = UrlQuery.of(Order.class)
            .includable(
                    property("customer"),
                    property("customer_address", "customer.address"),
                    property("employee"),
                    property("details"))
            .selectable(
                    property("id"),
                    property("freight"))
            .selectable("customer",
                    property("id"),
                    property("company_name", "companyName"))
            .selectable("customer_address",
                    property("city"),
                    property("country"))
            .selectable("employee", property("last_name"))
            .build();

    private static Parameters parameters(String... keysAndValues) {
        Map<String, List<String>> raw = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            raw.put(keysAndValues[i], Arrays.asList(keysAndValues[i + 1]));
        }
        return Parameters.of(raw);
    }

    private static ParsedQuery<Order> read(String... keysAndValues) {
        return ORDERS.read(parameters(keysAndValues));
    }

    @Test
    void theFieldsOfAnIncludedRelationAreRead() {
        ParsedQuery<Order> parsed = read("include", "customer", "fields[customer]", "id,company_name");

        assertThat(parsed.relationFields()).containsExactly(new SelectedRelation(
                "customer", "customer", List.of(new Selected("id", "id"), new Selected("company_name", "companyName"))));
    }

    @Test
    void withoutFieldsTheRootReadsAllItsDeclaredFieldsNextToTheRelation() {
        ParsedQuery<Order> parsed = read("include", "customer", "fields[customer]", "id");

        assertThat(parsed.fields()).containsExactly(new Selected("id", "id"), new Selected("freight", "freight"));
        assertThat(parsed.relationFields()).hasSize(1);
    }

    @Test
    void theFieldsOfTheRootAreKeptWhenTheyAreAsked() {
        ParsedQuery<Order> parsed = read("include", "customer", "fields", "freight", "fields[customer]", "id");

        assertThat(parsed.fields()).containsExactly(new Selected("freight", "freight"));
        assertThat(parsed.relationFields()).hasSize(1);
    }

    @Test
    void theFieldsOfARelationThatIsNotIncludedAreCheckedAndLeftOut() {
        ParsedQuery<Order> parsed = read("fields[customer]", "id");

        assertThat(parsed.relationFields()).isEmpty();
        assertThat(parsed.fields()).isEmpty();
        assertThatThrownBy(() -> read("fields[customer]", "garbage")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aRelationThroughSeveralLevelsReadsThePathOfItsInclude() {
        ParsedQuery<Order> parsed = read("include", "customer_address", "fields[customer_address]", "city");

        assertThat(parsed.relationFields()).containsExactly(
                new SelectedRelation("customer_address", "customer.address", List.of(new Selected("city", "city"))));
    }

    @Test
    void severalRelationsAreReadTogether() {
        ParsedQuery<Order> parsed = read(
                "include", "customer,employee", "fields[customer]", "id", "fields[employee]", "last_name");

        assertThat(parsed.relationFields()).extracting(SelectedRelation::relation)
                .containsExactlyInAnyOrder("customer", "employee");
    }

    @Test
    void onlyTheRelationsThatAreIncludedAreKept() {
        ParsedQuery<Order> parsed = read(
                "include", "employee", "fields[customer]", "id", "fields[employee]", "last_name");

        assertThat(parsed.relationFields()).extracting(SelectedRelation::relation).containsExactly("employee");
    }

    @Test
    void theFieldsOfARelationAreDeduplicatedAndTrimmed() {
        ParsedQuery<Order> parsed = read("include", "customer", "fields[customer]", " id , company_name,id ");

        assertThat(parsed.relationFields().get(0).fields()).extracting(Selected::name).containsExactly("id", "company_name");
    }

    @Test
    void noFieldsForARelationIsNotAnError() {
        ParsedQuery<Order> parsed = read("include", "customer", "fields[customer]", "");

        assertThat(parsed.relationFields()).isEmpty();
        assertThat(parsed.fields()).isEmpty();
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
        UrlQuery<Order> tolerant = UrlQuery.of(Order.class)
                .includable(property("customer"))
                .selectable("customer", property("id"))
                .ignoreUnknownFilters()
                .ignoreUnknownSorts()
                .ignoreUnknownIncludes()
                .build();

        assertThatThrownBy(() -> tolerant.read(parameters("include", "customer", "fields[customer]", "garbage")))
                .isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aDeclarationWithOnlyRelationFieldsDeclaresNoFieldForTheRoot() {
        UrlQuery<Order> onlyRelations = UrlQuery.of(Order.class)
                .includable(property("customer"))
                .selectable("customer", property("id"))
                .build();

        assertThatThrownBy(() -> onlyRelations.read(parameters("fields", "id")))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: fields=id; allowed: none");
        ParsedQuery<Order> parsed = onlyRelations.read(parameters("include", "customer", "fields[customer]", "id"));
        assertThat(parsed.fields()).isEmpty();
        assertThat(parsed.relationFields()).hasSize(1);
    }

    @Test
    void aDeclarationWithOnlyRootFieldsDeclaresNoRelation() {
        UrlQuery<Order> onlyRoot = UrlQuery.of(Order.class)
                .includable(property("customer"))
                .selectable(property("id"))
                .build();

        assertThatThrownBy(() -> onlyRoot.read(parameters("include", "customer", "fields[customer]", "id")))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: fields[customer]; allowed: none");
    }

    @Test
    void aDeclarationWithoutAnySelectableLeavesFieldsAlone() {
        UrlQuery<Order> none = UrlQuery.of(Order.class).includable(property("customer")).build();
        ParsedQuery<Order> parsed = none.read(parameters("include", "customer", "fields", "id", "fields[customer]", "id"));

        assertThat(parsed.fields()).isEmpty();
        assertThat(parsed.relationFields()).isEmpty();
    }

    @Test
    void aRelationCanBeDeclaredAfterItsFields() {
        UrlQuery<Order> late = UrlQuery.of(Order.class)
                .selectable("customer", property("id"))
                .includable(property("customer"))
                .build();

        assertThat(late.read(parameters("include", "customer", "fields[customer]", "id")).relationFields()).hasSize(1);
    }

    @Test
    void theFieldsOfARelationCanBeDeclaredInSeveralCalls() {
        UrlQuery<Order> split = UrlQuery.of(Order.class)
                .includable(property("customer"))
                .selectable("customer", property("id"))
                .selectable("customer", property("company_name", "companyName"))
                .build();

        assertThat(split.read(parameters("include", "customer", "fields[customer]", "id,company_name"))
                        .relationFields().get(0).fields())
                .hasSize(2);
    }

    @Test
    void fieldsOfARelationThatIsNotIncludableAreRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).selectable("customer", property("id")).build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("fields of an undeclared relation: customer");
    }

    @Test
    void fieldsOfARelationToAListAreRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(property("details"))
                        .selectable("details", property("quantity"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("fields of a relation to a list or of your own: details");
    }

    @Test
    void fieldsOfARelationOfYourOwnAreRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(new CustomIncludeEntry<Order>("shipped", new Object()))
                        .selectable("shipped", property("id"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("fields of a relation to a list or of your own: shipped");
    }

    @Test
    void aFieldOfARelationMustBeABasicAttributeOfTheRelatedEntity() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(property("customer"))
                        .selectable("customer", property("address"))
                        .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a basic attribute: address");
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(property("customer"))
                        .selectable("customer", property("city", "address.city"))
                        .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be an attribute of the entity itself: city");
    }

    @Test
    void aFieldThatDoesNotExistInTheRelatedEntityIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(property("customer"))
                        .selectable("customer", property("garbage"))
                        .build())
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void aFieldOfTheRootIsNotLookedUpInTheRelatedEntity() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(property("customer"))
                        .selectable("customer", property("freight"))
                        .build())
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void aFieldDeclaredTwiceForARelationIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class)
                        .includable(property("customer"))
                        .selectable("customer", property("id"), property("id", "companyName"))
                        .build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("field declared twice: id");
    }

    @Test
    void anEntryOfAnotherKindIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).selectable("customer", (io.github.mkjosias.querybuilder.entry.SelectEntry<?>) null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
