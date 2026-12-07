package io.github.josiasmk.querybuilder.jooq;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.jooq.Jooq.custom;
import static io.github.josiasmk.querybuilder.jooq.Jooq.includable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

class JooqPagesTests extends JooqTestBase {

    @SuppressWarnings("unchecked")
    private static Table<Record> orders() {
        return (Table<Record>) table("orders");
    }

    @SuppressWarnings("unchecked")
    private static Table<Record> customers() {
        return (Table<Record>) table("customers");
    }

    private static Result<Record> rows(QueryDeclaration<Record, ?> declaration, Table<Record> from, int size, String... keysAndValues) {
        Translator<Record> translator = Translator.of(declaration.read(parameters(keysAndValues)));
        return DSL_CONTEXT.select(translator.columns()).from(from)
                .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
    }

    private static List<String> names(Result<Record> rows) {
        return Arrays.stream(rows.fields()).map(Field::getName).toList();
    }

    @Test
    void relationsPage() {
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(orders()))
                .filterables(
                        bind("product", "order_details.product.name"),
                        bind("category", "order_details.product.category.name"),
                        bind("quantity", "order_details.quantity"))
                .includables(
                        bind("customer"),
                        bind("details", "order_details"),
                        bind("details_product", "order_details.product"))
                .build();

        assertThat(ids(declaration, "filter[product][some]", "Chai")).containsExactly(1, 4, 7, 11);
        Result<Record> rows = rows(declaration, orders(), 2, "include", "details_product", "filter[product][some]", "Chai");
        assertThat(names(rows)).contains("order_details");
        Result<?> lines = rows.get(0).get("order_details", Result.class);
        assertThat(lines).isNotEmpty();
    }

    @Test
    void columnsPage() {
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(orders()))
                .filterables(bind("status"))
                .selectables(bind("id"), bind("status"))
                .build();

        assertThat(names(rows(declaration, orders(), 20))).containsExactly("id", "status");
        assertThat(names(rows(declaration, orders(), 20, "fields", "status"))).containsExactly("status");
        Translator<Record> translator = Translator.of(declaration.read(parameters("filter[status]", "NEW")));
        assertThat(DSL_CONTEXT.fetchCount(orders(), translator.filters())).isEqualTo(3);

        QueryDeclaration<Record, ?> all = QueryDeclaration.of(Jooq.model(customers())).filterables(bind("country")).build();
        assertThat(ids(all, "filter[country]", "France")).hasSize(2);
    }

    @Test
    void customFiltersPage() {
        Table<Record> orders = orders();
        Field<String> status = orders.field("status", String.class);
        Field<LocalDate> orderDate = orders.field("order_date", LocalDate.class);
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(orders))
                .filterables(
                        custom("shipped", (Boolean shipped) -> shipped ? status.eq("SHIPPED") : status.ne("SHIPPED")),
                        custom("ordered_from", (LocalDate date) -> orderDate.ge(date))
                                .validate(date -> date.getYear() == 2026, "the date must be in 2026"))
                .build();

        assertThat(ids(declaration, "filter[shipped]", "true")).containsExactly(1, 2, 3, 5, 7, 8, 10, 11);
        assertThat(ids(declaration, "filter[shipped]", "false")).containsExactly(4, 6, 9, 12);
        assertThat(ids(declaration, "filter[ordered_from]", "2026-06-01")).containsExactly(10, 11, 12);
        assertThatThrownBy(() -> ids(declaration, "filter[ordered_from]", "2025-06-01"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("the date must be in 2026");
        assertThatThrownBy(() -> ids(declaration, "filter[ordered_from]", "yesterday"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("unreadable value: yesterday");
    }

    @Test
    void sortsPage() {
        QueryDeclaration<Record, ?> orders = QueryDeclaration.of(Jooq.model(orders()))
                .sortables(bind("freight"), bind("order_date"), bind("company", "customer.company_name"))
                .defaultSort("-order_date")
                .build();
        assertThat(ids(orders).subList(0, 3)).containsExactly(12, 11, 10);

        QueryDeclaration<Record, ?> customers = QueryDeclaration.of(Jooq.model(customers()))
                .sortables(
                        bind("company_name"),
                        custom("name_length", (table, ascending) -> ascending
                                ? DSL.length(table.field("company_name", String.class)).asc()
                                : DSL.length(table.field("company_name", String.class)).desc()))
                .build();
        assertThat(ids(customers, "sort", "name_length")).containsExactly("BONAP", "ERNSH", "HANAR", "FRUIT", "ALFKI");
    }

    @Test
    void computationsPage() {
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(orders()))
                .sortables(bind("order_date"))
                .includables(
                        includable.count("details_count", "order_details"),
                        includable.sum("quantity_total", "order_details.quantity"),
                        includable.count("big_lines", "order_details")
                                .where(line -> line.field("quantity", Integer.class).ge(10)),
                        includable.custom("double_freight",
                                (table, context) -> table.field("freight", java.math.BigDecimal.class).mul(2)))
                .build();

        Result<Record> rows = rows(declaration, orders(), 3, "include", "details_count,quantity_total,big_lines,double_freight", "sort", "order_date");
        assertThat(rows.getValues("details_count", Integer.class)).containsExactly(2, 3, 1);
        assertThat(rows.getValues("quantity_total", Integer.class)).containsExactly(14, 31, 5);
        assertThat(rows.getValues("big_lines", Integer.class)).containsExactly(1, 2, 0);
        assertThat(rows.getValues("double_freight", BigDecimal.class)).hasSize(3);
    }

    @Test
    void computationsOfARelationPage() {
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(customers()))
                .sortables(bind("company_name"))
                .includables(bind("orders"))
                .includables("orders",
                        includable.count("details_count", "order_details"),
                        includable.max("max_price", "order_details.unit_price"))
                .build();

        Result<Record> rows = rows(declaration, customers(), 1, "include", "orders,orders.details_count", "sort", "company_name");
        assertThat(rows.get(0).get("id", String.class)).isEqualTo("FRUIT");
        Result<?> orders = rows.get(0).get("orders", Result.class);
        assertThat(orders.getValues("id", Integer.class)).containsExactly(7, 8, 9);
        assertThat(orders.getValues("details_count", Integer.class)).containsExactly(2, 2, 3);
    }

    @Test
    void totalsPage() {
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(orders()))
                .filterables(bind("status"), bind("country", "customer.country"))
                .build();
        Table<Record> orders = orders();

        BaseQuery<Record> query = declaration.read(parameters("filter[status]", "SHIPPED"));
        Field<String> customer = orders.field("customer_id", String.class);
        Field<BigDecimal> total = DSL.sum(orders.field("freight", BigDecimal.class));
        Map<String, BigDecimal> totals = DSL_CONTEXT.select(customer, total)
                .from(orders)
                .where(Translator.of(query).filters())
                .groupBy(customer)
                .fetchMap(customer, total);

        assertThat(totals).containsOnlyKeys("ALFKI", "BONAP", "ERNSH", "FRUIT", "HANAR");
        assertThat(totals.get("ALFKI")).isEqualByComparingTo("95.48");
        assertThat(totals.get("BONAP")).isEqualByComparingTo("12.50");
        assertThat(totals.get("ERNSH")).isEqualByComparingTo("140.00");
        assertThat(totals.get("FRUIT")).isEqualByComparingTo("67.30");
        assertThat(totals.get("HANAR")).isEqualByComparingTo("33.10");
    }

    @Test
    void executePage() {
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(orders()))
                .filterables(bind("status"), bind("country", "customer.country"))
                .sortables(bind("order_date"))
                .build();
        Table<Record> orders = orders();

        BaseQuery<Record> query = declaration.read(parameters("filter[country]", "Austria"));
        Translator<Record> translator = Translator.of(query);
        Result<Record> open = DSL_CONTEXT.select(translator.columns()).from(orders)
                .where(translator.filters().and(orders.field("status", String.class).ne("CANCELLED")))
                .orderBy(translator.orderBy()).limit(20).fetch();

        assertThat(open.getValues("id", Integer.class)).containsExactly(5);
        Record one = DSL_CONTEXT.select(translator.columns()).from(orders)
                .where(translator.filters().and(orders.field("id", Integer.class).eq(5))).fetchOne();
        assertThat(one).isNotNull();
    }

    @Test
    void examplePage() {
        QueryDeclaration<Record, ?> declaration = QueryDeclaration.of(Jooq.model(orders()))
                .filterables(
                        bind("status"),
                        bind("order_date"),
                        bind("country", "customer.country"),
                        bind("freight").operators(GREATER_THAN))
                .sortables(bind("order_date"), bind("freight"))
                .includables(bind("customer"))
                .build();

        Result<Record> rows = rows(declaration, orders(), 2,
                "filter[country]", "France", "filter[freight][gt]", "20", "include", "customer", "sort", "-order_date");
        assertThat(rows.getValues("id", Integer.class)).containsExactly(12, 8);

        assertThatThrownBy(() -> ids(declaration, "filter[debtor]", "57")).isInstanceOf(UnknownParameterException.class);
        assertThatThrownBy(() -> ids(declaration, "filter[freight][lt]", "5")).isInstanceOf(UnknownParameterException.class);
        assertThatThrownBy(() -> ids(declaration, "include", "media")).isInstanceOf(UnknownParameterException.class);
        assertThatThrownBy(() -> ids(declaration, "sort", "created_at")).isInstanceOf(UnknownParameterException.class);
        assertThatThrownBy(() -> ids(declaration, "filter[order_date][gte]", "hier")).isInstanceOf(InvalidFilterValueException.class);
    }

    @Test
    void declarePage() {
        assertThatThrownBy(() -> QueryDeclaration.of(Jooq.model(orders())).filterables(bind("x", "nope")).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No property 'nope' found for table 'orders'");
    }
}
