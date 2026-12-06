package io.github.mkjosias.querybuilder.jooq;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.Declaration;
import io.github.mkjosias.querybuilder.web.EnableUrlQuerySupport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import org.jooq.Table;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@SpringJUnitWebConfig(FullChainTests.Application.class)
class FullChainTests {

    record CustomerResponse(String id, String companyName, String city) {}

    record OrderResponse(Integer id, LocalDate orderDate, BigDecimal freight, String status, CustomerResponse customer) {

        static OrderResponse from(Record row, ParsedQuery<Record> query) {
            CustomerResponse customer = null;
            if (query.includes("customer")) {
                Result<?> customers = row.get("customer", Result.class);
                customer = customers.isEmpty() ? null : new CustomerResponse(
                        customers.get(0).get("id", String.class),
                        customers.get(0).get("company_name", String.class),
                        customers.get(0).get("city", String.class));
            }
            return new OrderResponse(
                    row.get("id", Integer.class),
                    row.get("order_date", LocalDate.class),
                    row.get("freight", BigDecimal.class),
                    row.get("status", String.class),
                    customer);
        }
    }

    static class OrderRepository {

        private final DSLContext dsl;
        private final Table<Record> orders;

        @SuppressWarnings("unchecked")
        OrderRepository(DSLContext dsl) {
            this.dsl = dsl;
            this.orders = (Table<Record>) dsl.meta().getTables("orders").get(0);
        }

        @Declaration("orders")
        UrlQueryDeclaration<Record> urlQuery() {
            return UrlQuery.of(Jooq.model(orders))
                    .filterables(bind("status"), bind("country", "customer.country"))
                    .sortables(bind("order_date"))
                    .includables(bind("customer"))
                    .build();
        }

        Result<Record> findAll(ParsedQuery<Record> query, int size) {
            Translator<Record> translator = Translator.of(query);
            return dsl.select(translator.columns()).from(orders)
                    .where(translator.filters()).orderBy(translator.orderBy()).limit(size).fetch();
        }
    }

    @RestController
    static class OrderController {

        private final OrderRepository orders;

        OrderController(OrderRepository orders) {
            this.orders = orders;
        }

        @GetMapping("/orders")
        String index(@Declaration("orders") ParsedQuery<Record> query) {
            return orders.findAll(query, 20).map(row -> OrderResponse.from(row, query)).toString();
        }
    }

    @Configuration
    @EnableWebMvc
    @EnableUrlQuerySupport
    static class Application {

        @Bean
        OrderRepository orderRepository() {
            return new OrderRepository(JooqTestBase.DSL_CONTEXT);
        }

        @Bean
        OrderController orderController(OrderRepository orders) {
            return new OrderController(orders);
        }
    }

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void mvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void theControllerReceivesTheReadUrlAsAnArgument() throws Exception {
        String body = mvc.perform(get("/orders")
                        .param("filter[status]", "SHIPPED")
                        .param("filter[country]", "France")
                        .param("sort", "-order_date")
                        .param("include", "customer"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        System.out.println("PROBE " + body);
        assertThat(body).contains("id=8", "id=7", "id=3", "companyName=100% Fruit_Market");
        assertThat(body.indexOf("id=8")).isLessThan(body.indexOf("id=7"));
        assertThat(body.indexOf("id=7")).isLessThan(body.indexOf("id=3"));
    }
}
