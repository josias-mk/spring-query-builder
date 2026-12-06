package io.github.mkjosias.querybuilder.jooq;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jooq.Jooq.custom;
import static io.github.mkjosias.querybuilder.jooq.Jooq.includable;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

class DocumentationExamplesTests extends JooqTestBase {

    static class OrderQueries {

        static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
            return UrlQuery.of(Jooq.model(orders))
                    .filterables(
                            bind("status"),
                            bind("country", "customer.country"),
                            bind("product", "order_details.product.name"))
                    .sortables(
                            bind("order_date"),
                            bind("company", "customer.company_name"))
                    .includables(
                            bind("details", "order_details"),
                            includable.count("details_count", "order_details"))
                    .defaultSort("-order_date")
                    .build();
        }
    }

    static class OrderOwnCode {

        static UrlQueryDeclaration<Record> orders(Table<Record> orders) {
            Field<String> status = orders.field("status", String.class);
            Field<LocalDate> orderDate = orders.field("order_date", LocalDate.class);
            return UrlQuery.of(Jooq.model(orders))
                    .filterables(
                            custom("shipped", (Boolean shipped) -> shipped ? status.eq("SHIPPED") : status.ne("SHIPPED")),
                            custom("from", (LocalDate date) -> orderDate.ge(date))
                                    .validate(date -> date.getYear() == 2026, "the date must be in 2026"))
                    .sortables(custom("status_length", (table, ascending) -> ascending
                            ? DSL.length(table.field("status", String.class)).asc()
                            : DSL.length(table.field("status", String.class)).desc()))
                    .includables(
                            includable.count("big_lines", "order_details").where(line -> line.field("quantity", Integer.class).ge(10)),
                            includable.custom("double_freight", (table, context) -> table.field("freight", BigDecimal.class).mul(2)))
                    .build();
        }
    }

    @SuppressWarnings("unchecked")
    private static Table<Record> orders() {
        return (Table<Record>) table("orders");
    }

    @Test
    void theDeclarationOfThePageReadsTheUrl() {
        UrlQueryDeclaration<Record> declaration = OrderQueries.orders(orders());

        assertThat(ids(declaration, "filter[status]", "SHIPPED", "filter[country]", "France")).containsExactly(8, 7, 3);
        assertThat(ids(declaration).subList(0, 3)).containsExactly(12, 11, 10);
    }

    @Test
    void theCodeOfYourOwnReadsTheUrl() {
        UrlQueryDeclaration<Record> declaration = OrderOwnCode.orders(orders());

        assertThat(ids(declaration, "filter[shipped]", "1")).containsExactlyInAnyOrder(1, 2, 3, 5, 7, 8, 10, 11);
        assertThat(ids(declaration, "filter[from]", "2026-06-01")).containsExactlyInAnyOrder(10, 11, 12);
    }
}
