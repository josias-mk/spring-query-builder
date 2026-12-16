package io.github.josiasmk.querybuilder;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.request.Parameters;
import io.github.josiasmk.querybuilder.select.Selected;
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

    private static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Order.class)
            .selectables(
                    bind("id"),
                    bind("freight"),
                    bind("ordered_on", "orderDate"))
            .filterables(bind("order_date"))
            .sortables(bind("order_date"))
            .includables(bind("customer"))
            .build();

    private static Parameters parameters(String... keysAndValues) {
        Map<String, List<String>> raw = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            raw.put(keysAndValues[i], Arrays.asList(keysAndValues[i + 1]));
        }
        return Parameters.of(raw);
    }

    private static List<Selected> selected(QueryDeclaration<Order, ?> query, String value) {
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
    void withoutFieldsEveryDeclaredFieldIsRead() {
        assertThat(ORDERS.read(parameters()).fields()).extracting(Selected::name).containsExactly("id", "freight", "ordered_on");
    }

    @Test
    void aFieldAskedTwiceIsKeptOnce() {
        assertThat(selected(ORDERS, "id,freight,id")).extracting(Selected::name).containsExactly("id", "freight");
    }

    @Test
    void blankValuesAndSpacesAreHandled() {
        assertThat(selected(ORDERS, "")).extracting(Selected::name).containsExactly("id", "freight", "ordered_on");
        assertThat(selected(ORDERS, " , ,")).extracting(Selected::name).containsExactly("id", "freight", "ordered_on");
        assertThat(selected(ORDERS, " id , freight ")).extracting(Selected::name).containsExactly("id", "freight");
    }

    @Test
    void aNullValueReadsEveryDeclaredField() {
        assertThat(ORDERS.read(parameters("fields", null)).fields()).extracting(Selected::name).containsExactly("id", "freight", "ordered_on");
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
        QueryDeclaration<Order, ?> tolerant = QueryDeclaration.of(Order.class)
                .selectables(bind("id"))
                .ignoreUnknownFilters()
                .ignoreUnknownSorts()
                .ignoreUnknownIncludes()
                .build();

        assertThatThrownBy(() -> selected(tolerant, "garbage")).isInstanceOf(UnknownParameterException.class);
    }

    @Test
    void aDeclarationWithoutSelectableLeavesFieldsAlone() {
        QueryDeclaration<Order, ?> withoutFields = QueryDeclaration.of(Order.class).filterables(bind("order_date")).build();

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
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables(bind("garbage")))
                .isInstanceOf(PropertyReferenceException.class);
    }

    @Test
    void aFieldDeclaredTwiceIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables(bind("id"), bind("id", "orderDate")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("field declared twice: id");
    }

    @Test
    void aPathThroughARelationIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables(bind("company", "customer.companyName")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a column, not a path through a relation or an object: company");
    }

    @Test
    void aListOfEntitiesIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Order.class).selectables(bind("details")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field cannot be a relation or a collection: details");
    }

    @Test
    void aListOfBasicValuesIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Row.class).selectables(bind("tags")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field cannot be a relation or a collection: tags");
    }

    @Test
    void aFieldOfAnObjectOfTheEntityIsRefused() {
        assertThatThrownBy(() -> QueryDeclaration.of(Row.class).selectables(bind("city", "address.city")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a selectable field must be a column, not a path through a relation or an object: city");
    }

    @Test
    void everyBasicTypeIsAccepted() {
        QueryDeclaration<Row, ?> row = QueryDeclaration.of(Row.class)
                .selectables(
                        bind("text"),
                        bind("count"),
                        bind("wrapped"),
                        bind("flag"),
                        bind("symbol"),
                        bind("status"),
                        bind("tracking"),
                        bind("moment"),
                        bind("instant"),
                        bind("legacy"),
                        bind("bytes"))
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
