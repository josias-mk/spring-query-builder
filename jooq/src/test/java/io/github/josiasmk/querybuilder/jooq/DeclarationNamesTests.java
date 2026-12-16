package io.github.josiasmk.querybuilder.jooq;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.web.EnableQuerySupport;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Table;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

class DeclarationNamesTests {

    @SuppressWarnings("unchecked")
    private static Table<Record> table(String name) {
        return (Table<Record>) JooqTestBase.DSL_CONTEXT.meta().getTables(name).get(0);
    }

    static class TwoTables {

        @Declaration
        QueryDeclaration<Record, ?> orders() {
            return QueryDeclaration.of(Jooq.model(table("orders"))).filterables(bind("status")).build();
        }

        @Declaration
        QueryDeclaration<Record, ?> customers() {
            return QueryDeclaration.of(Jooq.model(table("customers"))).filterables(bind("city")).build();
        }
    }

    static class OneTable {

        @Declaration
        QueryDeclaration<Record, ?> orders() {
            return QueryDeclaration.of(Jooq.model(table("orders"))).filterables(bind("status")).build();
        }
    }

    static class SameTableTwice {

        @Declaration
        QueryDeclaration<Record, ?> orders() {
            return QueryDeclaration.of(Jooq.model(table("orders"))).filterables(bind("status")).build();
        }

        @Declaration
        QueryDeclaration<Record, ?> sameOrders() {
            return QueryDeclaration.of(Jooq.model(table("orders"))).filterables(bind("freight")).build();
        }
    }

    static class SameTableStaff {

        @Declaration
        QueryDeclaration<Record, ?> orders() {
            return QueryDeclaration.of(Jooq.model(table("orders"))).filterables(bind("status")).build();
        }

        @Declaration("staff")
        QueryDeclaration<Record, ?> staffOrders() {
            return QueryDeclaration.of(Jooq.model(table("orders"))).filterables(bind("status"), bind("freight")).build();
        }
    }

    @RestController
    static class NamedByTable {

        @GetMapping("/orders")
        String orders(@Declaration("orders") Query<Record> query) {
            return "orders";
        }

        @GetMapping("/customers")
        String customers(@Declaration("customers") Query<Record> query) {
            return "customers";
        }
    }

    @RestController
    static class Unannotated {

        @GetMapping("/orders")
        String orders(Query<Record> query) {
            return "orders";
        }
    }

    @RestController
    static class Staff {

        @GetMapping("/orders")
        String orders(@Declaration("orders") Query<Record> query) {
            return "orders";
        }

        @GetMapping("/staff/orders")
        String staff(@Declaration("staff") Query<Record> query) {
            return "staff";
        }
    }

    @Configuration
    @EnableWebMvc
    @EnableQuerySupport
    static class TwoTablesConfiguration {
        @Bean TwoTables declarations() { return new TwoTables(); }
        @Bean NamedByTable controller() { return new NamedByTable(); }
    }

    @Configuration
    @EnableWebMvc
    @EnableQuerySupport
    static class TwoTablesUnannotatedConfiguration {
        @Bean TwoTables declarations() { return new TwoTables(); }
        @Bean Unannotated controller() { return new Unannotated(); }
    }

    @Configuration
    @EnableWebMvc
    @EnableQuerySupport
    static class OneTableConfiguration {
        @Bean OneTable declarations() { return new OneTable(); }
        @Bean Unannotated controller() { return new Unannotated(); }
    }

    @Configuration
    @EnableWebMvc
    @EnableQuerySupport
    static class SameTableTwiceConfiguration {
        @Bean SameTableTwice declarations() { return new SameTableTwice(); }
        @Bean Unannotated controller() { return new Unannotated(); }
    }

    @Configuration
    @EnableWebMvc
    @EnableQuerySupport
    static class SameTableStaffConfiguration {
        @Bean SameTableStaff declarations() { return new SameTableStaff(); }
        @Bean Staff controller() { return new Staff(); }
    }

    private static AnnotationConfigWebApplicationContext start(Class<?> configuration) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(configuration);
        context.refresh();
        return context;
    }

    private static int status(AnnotationConfigWebApplicationContext context, String path, String filter, String value) throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        return mvc.perform(get(path).param(filter, value)).andReturn().getResponse().getStatus();
    }

    @Test
    void twoTablesNeedNoNameOnTheirDeclarations() throws Exception {
        AnnotationConfigWebApplicationContext context = start(TwoTablesConfiguration.class);
        assertThat(status(context, "/orders", "filter[status]", "SHIPPED")).isEqualTo(200);
        assertThat(status(context, "/customers", "filter[city]", "Lyon")).isEqualTo(200);
        assertThatThrownBy(() -> status(context, "/orders", "filter[city]", "Lyon"))
                .hasRootCauseMessage("undeclared parameter: filter[city]; allowed: status");
    }

    @Test
    void aSingleTableNeedsNoNameAnywhere() throws Exception {
        AnnotationConfigWebApplicationContext context = start(OneTableConfiguration.class);
        assertThat(status(context, "/orders", "filter[status]", "SHIPPED")).isEqualTo(200);
    }

    @Test
    void severalTablesAndAParameterWithoutNameAreRefusedAtStartup() {
        assertThatThrownBy(() -> start(TwoTablesUnannotatedConfiguration.class))
                .hasMessageContaining("several declarations for org.jooq.Record: [customers, orders]")
                .hasMessageContaining("@Declaration(\"name\")");
    }

    @Test
    void twoDeclarationsOfTheSameTableAreRefusedWithoutAName() {
        assertThatThrownBy(() -> start(SameTableTwiceConfiguration.class))
                .hasMessageContaining("two declarations named 'orders' for org.jooq.Record");
    }

    @Test
    void aNameSeparatesTwoDeclarationsOfTheSameTable() throws Exception {
        AnnotationConfigWebApplicationContext context = start(SameTableStaffConfiguration.class);
        assertThat(status(context, "/staff/orders", "filter[freight]", "30")).isEqualTo(200);
        assertThatThrownBy(() -> status(context, "/orders", "filter[freight]", "30"))
                .hasRootCauseMessage("undeclared parameter: filter[freight]; allowed: status");
    }
}
