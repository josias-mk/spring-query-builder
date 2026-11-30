package io.github.mkjosias.querybuilder.web;

import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.mkjosias.querybuilder.error.UrlQueryException;
import io.github.mkjosias.querybuilder.include.Include;
import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.web.model.Customer;
import io.github.mkjosias.querybuilder.web.model.Order;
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

@SpringJUnitWebConfig(UrlQueryArgumentResolverTests.Application.class)
class UrlQueryArgumentResolverTests {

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
                .andExpect(content().string("sort=total: ASC includes=[customer]"));
    }

    @Test
    void theDefaultSortOfTheDeclarationApplies() throws Exception {
        mvc.perform(get("/admin/orders"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=total: DESC includes=[]"));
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
                .andExpect(content().string("sort=placedAt: ASC includes=[]"));
        mvc.perform(get("/orders").param("filter[status]", "paid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("filter[status]"));
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("sort=total"));
    }

    @Test
    void aBeanOfThatNameDeclaresTheQuery() throws Exception {
        mvc.perform(get("/archive/orders").param("filter[status]", "paid"))
                .andExpect(status().isOk());
        mvc.perform(get("/archive/orders").param("sort", "total"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aParameterWithoutNameUsesTheOnlyDeclarationOfItsEntity() throws Exception {
        mvc.perform(get("/customers").param("sort", "-name"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=name: DESC includes=[]"));
    }

    @Test
    void aMissingDeclarationFailsWithTheNameAndTheEntity() {
        assertThatThrownBy(() -> mvc.perform(get("/unknown/orders")))
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .rootCause()
                .hasMessageContaining("no declaration named 'nope'")
                .hasMessageContaining(Order.class.getName());
    }

    @Configuration
    @EnableWebMvc
    @Import(UrlQueryWebConfiguration.class)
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
        JpaUrlQuery<Order> archive() {
            return JpaUrlQuery.of(Order.class).filterable(property("status")).build();
        }

        @Bean
        JpaUrlQuery<Customer> customers() {
            return JpaUrlQuery.of(Customer.class).sortable(property("name")).build();
        }
    }

    @RestController
    static class OrderController {

        @GetMapping("/admin/orders")
        String admin(@UrlQuery("admin") JpaParsedQuery<Order> query) {
            return describe(query);
        }

        @GetMapping("/orders")
        String partner(@UrlQuery("partner") JpaParsedQuery<Order> query) {
            return describe(query);
        }

        @GetMapping("/archive/orders")
        String archive(@UrlQuery("archive") JpaParsedQuery<Order> query) {
            return describe(query);
        }

        @GetMapping("/customers")
        String customers(JpaParsedQuery<Customer> query) {
            return describe(query);
        }

        @GetMapping("/unknown/orders")
        String unknown(@UrlQuery("nope") JpaParsedQuery<Order> query) {
            return describe(query);
        }

        @UrlQueryDeclaration("admin")
        void admin(JpaUrlQuery.Builder<Order> urlQuery) {
            urlQuery.filterable(property("status"))
                    .sortable(property("total"))
                    .includable(property("customer"))
                    .defaultSort("-total");
        }

        @UrlQueryDeclaration("partner")
        void partner(JpaUrlQuery.Builder<Order> urlQuery) {
            urlQuery.sortable(property("placed_at"));
        }

        private static String describe(JpaParsedQuery<?> query) {
            List<String> includes = query.includes().stream().map(Include::name).toList();
            return "sort=" + query.sort() +" includes=" + includes;
        }
    }

    @RestControllerAdvice
    static class ErrorHandler {

        @ExceptionHandler(UrlQueryException.class)
        ResponseEntity<String> handle(UrlQueryException exception) {
            return ResponseEntity.status(exception.status()).body(exception.parameter());
        }
    }
}
