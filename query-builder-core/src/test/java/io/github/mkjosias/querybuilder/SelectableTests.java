package io.github.mkjosias.querybuilder;

import static io.github.mkjosias.querybuilder.entry.Entries.property;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import io.github.mkjosias.querybuilder.select.Selected;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.core.PropertyReferenceException;

class SelectableTests {

    private static final UrlQuery<Order> ORDERS = UrlQuery.of(Order.class)
            .selectable(
                    property("id"),
                    property("freight"),
                    property("ordered_on", "orderDate"))
            .filterable(property("order_date"))
            .sortable(property("order_date"))
            .includable(property("customer"))
            .build();

    private static Parameters parameters(String... keysAndValues) {
        Map<String, List<String>> raw = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            raw.put(keysAndValues[i], Arrays.asList(keysAndValues[i + 1]));
        }
        return Parameters.of(raw);
    }

    private static List<Selected> selected(UrlQuery<Order> query, String value) {
        return query.read(parameters("fields", value)).fields();
    }

    @Test
    void theFieldsComeInTheOrderOfTheUrl() {
        assertThat(selected(ORDERS, "freight,id"))
                .containsExactly(new Selected("freight", "freight"), new Selected("id", "id"));
    }

    @Test
    void aFieldWithAnotherNameThanItsPathReadsThePath() {
        assertThat(selected(ORDERS, "ordered_on")).containsExactly(new Selected("ordered_on", "orderDate"));
    }

    @Test
    void withoutFieldsTheListIsEmpty() {
        assertThat(ORDERS.read(parameters()).fields()).isEmpty();
    }

    @Test
    void aFieldAskedTwiceIsKeptOnce() {
        assertThat(selected(ORDERS, "id,freight,id")).extracting(Selected::name).containsExactly("id", "freight");
    }

    @Test
    void blankValuesAndSpacesAreHandled() {
        assertThat(selected(ORDERS, "")).isEmpty();
        assertThat(selected(ORDERS, " , ,")).isEmpty();
        assertThat(selected(ORDERS, " id , freight ")).extracting(Selected::name).containsExactly("id", "freight");
    }

    @Test
    void aNullValueIsNotAField() {
        assertThat(ORDERS.read(parameters("fields", null)).fields()).isEmpty();
    }

    @Test
    void anUnknownFieldIsRefusedWithTheDeclaredNames() {
        assertThatThrownBy(() -> selected(ORDERS, "garbage"))
                .isInstanceOfSatisfying(UnknownParameterException.class, e -> {
                    assertThat(e.status()).isEqualTo(400);
                    assertThat(e.parameter()).isEqualTo("fields=garbage");
                    assertThat(e.getMessage()).isEqualTo("undeclared parameter: fields=garbage; allowed: freight, id, ordered_on");
                });
    }

    @Test
    void oneUnknownFieldAmongKnownOnesRefusesTheWholeList() {
        assertThatThrownBy(() -> selected(ORDERS, "id,garbage,freight")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void thePathOfAFieldIsNotAFieldName() {
        assertThatThrownBy(() -> selected(ORDERS, "orderDate")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void ignoringUnknownFiltersSortsAndRelationsDoesNotIgnoreUnknownFields() {
        UrlQuery<Order> tolerant = UrlQuery.of(Order.class)
                .selectable(property("id"))
                .ignoreUnknownFilters()
                .ignoreUnknownSorts()
                .ignoreUnknownIncludes()
                .build();

        assertThatThrownBy(() -> selected(tolerant, "garbage")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aDeclarationWithoutSelectableLeavesFieldsAlone() {
        UrlQuery<Order> withoutFields = UrlQuery.of(Order.class).filterable(property("order_date")).build();

        assertThat(withoutFields.read(parameters("fields", "anything")).fields()).isEmpty();
    }

    @Test
    void fieldsDoNotChangeTheOtherParts() {
        var parsed = ORDERS.read(parameters("fields", "id", "filter[order_date]", "2026-07-01", "sort", "-order_date", "include", "customer"));

        assertThat(parsed.condition()).isPresent();
        assertThat(parsed.sort().isSorted()).isTrue();
        assertThat(parsed.includes()).hasSize(1);
        assertThat(parsed.fields()).hasSize(1);
    }

    @Test
    void aFieldNameThatIsNotInTheEntityIsRefusedWhenTheDeclarationIsBuilt() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).selectable(property("garbage")))
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void aFieldDeclaredTwiceIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).selectable(property("id"), property("id", "orderDate")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("field declared twice: id");
    }

    @Test
    void aPathThroughARelationIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).selectable(property("company", "customer.companyName")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be an attribute of the entity itself: company");
    }

    @Test
    void aRelationToAnEntityIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).selectable(property("customer")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a basic attribute: customer");
    }

    @Test
    void aListOfEntitiesIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Order.class).selectable(property("details")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a basic attribute: details");
    }

    @Test
    void aListOfBasicValuesIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Row.class).selectable(property("tags")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a basic attribute: tags");
    }

    @Test
    void anObjectOfTheEntityIsRefused() {
        assertThatThrownBy(() -> UrlQuery.of(Row.class).selectable(property("address")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a basic attribute: address");
        assertThatThrownBy(() -> UrlQuery.of(Row.class).selectable(property("city", "address.city")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be an attribute of the entity itself: city");
    }

    @Test
    void everyBasicTypeIsAccepted() {
        UrlQuery<Row> row = UrlQuery.of(Row.class)
                .selectable(
                        property("text"),
                        property("count"),
                        property("wrapped"),
                        property("flag"),
                        property("symbol"),
                        property("status"),
                        property("tracking"),
                        property("moment"),
                        property("instant"),
                        property("legacy"),
                        property("bytes"))
                .build();

        assertThat(row.read(parameters("fields", "text,count,wrapped,flag,symbol,status,tracking,moment,instant,legacy,bytes")).fields())
                .hasSize(11);
    }

    public static class Row {

        private String text;
        private int count;
        private Long wrapped;
        private boolean flag;
        private char symbol;
        private Status status;
        private UUID tracking;
        private LocalDateTime moment;
        private Instant instant;
        private Date legacy;
        private byte[] bytes;
        private List<String> tags;
        private Address address;

        public enum Status {
            NEW,
            SHIPPED
        }

        public static class Address {

            private String city;
        }
    }
}
