package io.github.josiasmk.querybuilder.jooq;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;
import static io.github.josiasmk.querybuilder.jooq.Jooq.includable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

class JooqCustomTests extends JooqTestBase {

    private static final Field<String> STATUS = table("orders").field("status", String.class);
    private static final Field<LocalDate> ORDER_DATE = table("orders").field("order_date").coerce(LocalDate.class);
    private static final Field<BigDecimal> FREIGHT = table("orders").field("freight").coerce(BigDecimal.class);

    record Range(BigDecimal min, BigDecimal max) {}

    static final class FreightRange implements JooqFilterQuery<Range> {

        @Override
        public Range convert(String raw) {
            String[] parts = raw.split(":", 2);
            if (parts.length != 2) {
                throw new IllegalArgumentException("expected min:max, for example 30:70");
            }
            return new Range(new BigDecimal(parts[0]), new BigDecimal(parts[1]));
        }

        @Override
        public void validate(Range range) {
            if (range.min().compareTo(range.max()) > 0) {
                throw new IllegalArgumentException("the minimum must not exceed the maximum");
            }
        }

        @Override
        public Condition condition(Range range) {
            return FREIGHT.between(range.min(), range.max());
        }
    }

    record Place(String country, String city) {}

    static final class PlaceFilter implements JooqFilterQuery<Place> {

        private final Field<String> customerId = table("orders").field("customer_id", String.class);
        private final Table<?> customers = table("customers");

        @Override
        public Place convert(String raw) {
            String[] parts = raw.split(":", 2);
            if (parts.length != 2) {
                throw new IllegalArgumentException("expected country:city, for example France:Lyon");
            }
            return new Place(parts[0], parts[1]);
        }

        @Override
        public void validate(Place place) {
            if (place.country().isBlank() || place.city().isBlank()) {
                throw new IllegalArgumentException("expected country:city, for example France:Lyon");
            }
        }

        @Override
        public Condition condition(Place place) {
            return customerId.in(DSL.select(customers.field("id", String.class)).from(customers).where(
                    customers.field("country", String.class).eq(place.country())
                            .and(customers.field("city", String.class).eq(place.city()))));
        }
    }

    private static final QueryDeclaration<Record, ?> ORDERS = JooqTestBase.<Record>declare("orders")
            .filterables(
                    custom("place", new PlaceFilter()),
                    custom("freight_range", new FreightRange()),
                    custom("shipped", (Boolean shipped) -> shipped ? STATUS.eq("SHIPPED") : STATUS.ne("SHIPPED")),
                    custom("from", (LocalDate date) -> ORDER_DATE.ge(date))
                            .validate(date -> date.getYear() == 2026, "the date must be in 2026"))
            .includables(
                    includable.count("big_lines", "order_details").where(line -> line.field("quantity", Integer.class).ge(10)),
                    includable.custom("double_freight", (table, context) -> table.field("freight", BigDecimal.class).mul(2)))
            .build();

    private static final QueryDeclaration<Record, ?> CUSTOMERS = JooqTestBase.<Record>declare("customers")
            .sortables(custom("name_length", (table, ascending) -> ascending
                    ? DSL.length(table.field("company_name", String.class)).asc()
                    : DSL.length(table.field("company_name", String.class)).desc()))
            .build();

    @Test
    void aFilterOfYourOwnReadsItsTypedValue() {
        assertThat(ids(ORDERS, "filter[shipped]", "1")).containsExactly(1, 2, 3, 5, 7, 8, 10, 11);
        assertThat(ids(ORDERS, "filter[shipped]", "false")).containsExactly(4, 6, 9, 12);
        assertThat(ids(ORDERS, "filter[from]", "2026-06-01")).containsExactly(10, 11, 12);
    }

    @Test
    void aFilterClassReachesTheCustomerOfTheOrder() {
        assertThat(ids(ORDERS, "filter[place]", "France:Lyon")).containsExactly(7, 8, 9);
        assertThatThrownBy(() -> ids(ORDERS, "filter[place]", "Lyon"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("expected country:city, for example France:Lyon");
    }

    @Test
    void aFilterClassReadsChecksAndTurnsTheValueIntoACondition() {
        assertThat(ids(ORDERS, "filter[freight_range]", "30:70")).containsExactly(2, 8, 10, 12);
        assertThatThrownBy(() -> ids(ORDERS, "filter[freight_range]", "30"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("expected min:max, for example 30:70");
        assertThatThrownBy(() -> ids(ORDERS, "filter[freight_range]", "70:30"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("the minimum must not exceed the maximum");
    }

    @Test
    void aFilterOfYourOwnRefusesAValueItsRuleRefuses() {
        assertThatThrownBy(() -> ids(ORDERS, "filter[from]", "2025-06-01"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("the date must be in 2026");
        assertThatThrownBy(() -> ids(ORDERS, "filter[from]", "yesterday"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("unreadable value: yesterday");
    }

    @Test
    void aSortOfYourOwnComesBeforeTheKey() {
        assertThat(ids(CUSTOMERS, "sort", "-name_length")).containsExactly("ALFKI", "FRUIT", "HANAR", "ERNSH", "BONAP");
    }

    @Test
    void aComputationCanBeLimitedOrWrittenByYou() {
        BaseQuery<Record> query = ORDERS.read(parameters("include", "big_lines,double_freight"));
        Map<Object, List<Object>> values = DSL_CONTEXT.select(Jooq.table(ORDERS).field("id"))
                .select(Translator.of(query).computedSelections())
                .from(Jooq.table(ORDERS))
                .where(Translator.of(query).filters())
                .fetch()
                .stream()
                .collect(Collectors.toMap(row -> row.get(0), row -> List.of(row.get("big_lines"),
                        String.valueOf(row.get("double_freight")))));

        assertThat(values.get(1)).containsExactly(1L, "58.92");
        assertThat(values.get(2)).containsExactly(2L, "122.04");
        assertThat(values.get(6)).containsExactly(0L, "null");
    }
}
