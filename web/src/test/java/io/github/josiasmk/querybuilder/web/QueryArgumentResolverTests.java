package io.github.josiasmk.querybuilder.web;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.error.QueryException;
import io.github.josiasmk.querybuilder.include.Include;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.jpa.Translator;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import io.github.josiasmk.querybuilder.web.model.Customer;
import io.github.josiasmk.querybuilder.web.model.Order;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@SpringJUnitWebConfig(QueryArgumentResolverTests.Application.class)
class QueryArgumentResolverTests {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void mvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void theNamedMethodOfTheControllerDeclaresTheQuery() throws Exception {
        mvc.perform(get("/admin/orders").param("sort", "total").param("include", "customer"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=total: ASC, NULLS_LAST includes=[customer]"));
    }

    @Test
    void theDefaultSortOfTheDeclarationApplies() throws Exception {
        mvc.perform(get("/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=total: DESC, NULLS_LAST includes=[]"));
    }

    @Test
    void aFilterTheDeclarationAllowsIsRead() throws Exception {
        mvc.perform(get("/admin/orders").param("filter[status]", "paid"))
                .andExpect(status().isOk());
    }

    @Test
    void theSameEntityHasAnotherDeclarationInAnotherEndpoint() throws Exception {
        mvc.perform(get("/orders").param("sort", "placed_at"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=placedAt: ASC, NULLS_LAST includes=[]"));
        mvc.perform(get("/orders").param("filter[status]", "paid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("filter[status]"));
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("sort=total"));
    }

    @Test
    void anAnnotatedMethodOfAnyBeanDeclaresTheQuery() throws Exception {
        mvc.perform(get("/archive/orders").param("filter[status]", "paid"))
                .andExpect(status().isOk());
        mvc.perform(get("/archive/orders").param("sort", "total"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aParameterWithoutNameUsesTheDeclarationWithoutNameOfItsEntity() throws Exception {
        mvc.perform(get("/customers").param("sort", "-name"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=name: DESC, NULLS_LAST includes=[]"));
    }

    @Configuration
    @EnableWebMvc
    @Import(QueryWebConfiguration.class)
    static class Application {

        @Bean
        OrderController orderController() {
            return new OrderController();
        }

        @Bean
        ErrorHandler errorHandler() {
            return new ErrorHandler();
        }

        @Bean
        Declarations declarations() {
            return new Declarations();
        }
    }

    static class Declarations {

        @Declaration("archive")
        QueryDeclaration<Order, ?> archive() {
            return QueryDeclaration.of(Jpa.model(Order.class)).filterables(bind("status")).build();
        }

        @Declaration
        QueryDeclaration<Customer, ?> customers() {
            return QueryDeclaration.of(Jpa.model(Customer.class)).sortables(bind("name")).build();
        }
    }

    @RestController
    static class OrderController {

        @GetMapping("/admin/orders")
        String admin(@Declaration("admin") BaseQuery<Order> query) {
            return describe(query);
        }

        @GetMapping("/orders")
        String partner(@Declaration("partner") BaseQuery<Order> query) {
            return describe(query);
        }

        @GetMapping("/archive/orders")
        String archive(@Declaration("archive") BaseQuery<Order> query) {
            return describe(query);
        }

        @GetMapping("/customers")
        String customers(BaseQuery<Customer> query) {
            return describe(query);
        }

        @Declaration("admin")
        QueryDeclaration<Order, ?> adminQuery() {
            return QueryDeclaration.of(Jpa.model(Order.class))
                    .filterables(
                            bind("status"))
                    .sortables(
                            bind("total"))
                    .includables(
                            bind("customer"))
                    .defaultSort("-total")
                    .build();
        }

        @Declaration("partner")
        QueryDeclaration<Order, ?> partnerQuery() {
            return QueryDeclaration.of(Jpa.model(Order.class))
                    .sortables(
                            bind("placed_at"))
                    .build();
        }

        private static String describe(BaseQuery<?> query) {
            List<String> includes = query.includes().stream().map(Include::name).toList();
            return "sort=" + Translator.of(query).sort() +" includes=" + includes;
        }
    }

    @RestControllerAdvice
    static class ErrorHandler {

        @ExceptionHandler(QueryException.class)
        ResponseEntity<String> handle(QueryException exception) {
            return ResponseEntity.status(exception.status()).body(exception.parameter());
        }
    }
}
