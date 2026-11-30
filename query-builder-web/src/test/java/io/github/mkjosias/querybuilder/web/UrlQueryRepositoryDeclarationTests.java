package io.github.mkjosias.querybuilder.web;

import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.mkjosias.querybuilder.error.UrlQueryException;
import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import io.github.mkjosias.querybuilder.web.model.Order;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mapping.PersistentEntity;
import org.springframework.data.repository.core.EntityInformation;
import org.springframework.data.repository.core.RepositoryInformation;
import org.springframework.data.repository.core.support.RepositoryFactoryInformation;
import org.springframework.data.repository.core.support.RepositoryFragmentsContributor;
import org.springframework.data.repository.query.QueryMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

class UrlQueryRepositoryDeclarationTests {

    private final List<AnnotationConfigWebApplicationContext> contexts = new ArrayList<>();

    @AfterEach
    void close() {
        contexts.forEach(AnnotationConfigWebApplicationContext::close);
    }

    @Test
    void theUrlQueryMethodOfTheRepositoryDeclaresTheQuery() throws Exception {
        MockMvc mvc = mvc(Single.class);
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=total: ASC"));
        mvc.perform(get("/orders").param("sort", "status"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("sort=status"));
    }

    @Test
    void aMethodOfTheRepositoryNamedLikeTheParameterDeclaresTheQuery() throws Exception {
        MockMvc mvc = mvc(Single.class);
        mvc.perform(get("/partner/orders").param("sort", "placed_at"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=placedAt: ASC"));
        mvc.perform(get("/partner/orders").param("sort", "total"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aNamedDeclarationAbsentFromTheRepositoryFailsWithTheNameAndTheEntity() {
        MockMvc mvc = mvc(Single.class);
        assertThatThrownBy(() -> mvc.perform(get("/unknown/orders")))
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .rootCause()
                .hasMessageContaining("no declaration named 'nope'")
                .hasMessageContaining(Order.class.getName());
    }

    @Test
    void ofTwoRepositoriesForOneEntityThePrimaryOneDeclaresTheQuery() throws Exception {
        MockMvc mvc = mvc(PrimaryAmongTwo.class);
        mvc.perform(get("/orders").param("sort", "status"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=status: ASC"));
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ofTwoRepositoriesForOneEntityWithoutPrimaryTheFirstRegisteredDeclaresTheQuery() throws Exception {
        MockMvc mvc = mvc(FirstAmongTwo.class);
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=total: ASC"));
        mvc.perform(get("/orders").param("sort", "status"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theMethodOfTheControllerWinsOverTheRepository() throws Exception {
        MockMvc mvc = mvc(ControllerAndRepository.class);
        mvc.perform(get("/orders").param("sort", "status"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=status: ASC"));
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aRepositoryMethodThatDoesNotReturnAJpaUrlQueryIsNotADeclaration() {
        MockMvc mvc = mvc(WrongReturnType.class);
        assertThatThrownBy(() -> mvc.perform(get("/orders")))
                .hasRootCauseInstanceOf(IllegalStateException.class)
                .rootCause()
                .hasMessageContaining("no declaration named ''");
    }

    private MockMvc mvc(Class<?> configuration) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(configuration);
        context.refresh();
        contexts.add(context);
        return MockMvcBuilders.webAppContextSetup(context).build();
    }

    interface OrderRepository {

        default JpaUrlQuery<Order> urlQuery() {
            return JpaUrlQuery.of(Order.class).sortable(property("total")).build();
        }

        default JpaUrlQuery<Order> partner() {
            return JpaUrlQuery.of(Order.class).sortable(property("placed_at")).build();
        }
    }

    interface AuditOrderRepository {

        default JpaUrlQuery<Order> urlQuery() {
            return JpaUrlQuery.of(Order.class).sortable(property("status")).build();
        }
    }

    interface WrongReturnTypeRepository {

        default String urlQuery() {
            return "not a declaration";
        }
    }

    @Configuration
    @EnableWebMvc
    @Import(UrlQueryWebConfiguration.class)
    static class Web {

        @Bean
        ErrorHandler errorHandler() {
            return new ErrorHandler();
        }
    }

    @Configuration
    @Import(Web.class)
    static class Single {

        @Bean
        Controller controller() {
            return new Controller();
        }

        @Bean
        RepositoryOf<OrderRepository> orders() {
            return new RepositoryOf<>(OrderRepository.class, Order.class, new OrderRepository() {});
        }
    }

    @Configuration
    @Import(Web.class)
    static class PrimaryAmongTwo {

        @Bean
        Controller controller() {
            return new Controller();
        }

        @Bean
        RepositoryOf<OrderRepository> orders() {
            return new RepositoryOf<>(OrderRepository.class, Order.class, new OrderRepository() {});
        }

        @Bean
        @Primary
        RepositoryOf<AuditOrderRepository> auditOrders() {
            return new RepositoryOf<>(AuditOrderRepository.class, Order.class, new AuditOrderRepository() {});
        }
    }

    @Configuration
    @Import(Web.class)
    static class FirstAmongTwo {

        @Bean
        Controller controller() {
            return new Controller();
        }

        @Bean
        RepositoryOf<OrderRepository> orders() {
            return new RepositoryOf<>(OrderRepository.class, Order.class, new OrderRepository() {});
        }

        @Bean
        RepositoryOf<AuditOrderRepository> auditOrders() {
            return new RepositoryOf<>(AuditOrderRepository.class, Order.class, new AuditOrderRepository() {});
        }
    }

    @Configuration
    @Import(Web.class)
    static class ControllerAndRepository {

        @Bean
        DeclaringController controller() {
            return new DeclaringController();
        }

        @Bean
        RepositoryOf<OrderRepository> orders() {
            return new RepositoryOf<>(OrderRepository.class, Order.class, new OrderRepository() {});
        }
    }

    @Configuration
    @Import(Web.class)
    static class WrongReturnType {

        @Bean
        Controller controller() {
            return new Controller();
        }

        @Bean
        RepositoryOf<WrongReturnTypeRepository> orders() {
            return new RepositoryOf<>(WrongReturnTypeRepository.class, Order.class, new WrongReturnTypeRepository() {});
        }
    }

    @RestController
    static class Controller {

        @GetMapping("/orders")
        String orders(JpaParsedQuery<Order> query) {
            return "sort=" + query.sort();
        }

        @GetMapping("/partner/orders")
        String partner(@UrlQuery("partner") JpaParsedQuery<Order> query) {
            return "sort=" + query.sort();
        }

        @GetMapping("/unknown/orders")
        String unknown(@UrlQuery("nope") JpaParsedQuery<Order> query) {
            return "sort=" + query.sort();
        }
    }

    @RestController
    static class DeclaringController {

        @GetMapping("/orders")
        String orders(JpaParsedQuery<Order> query) {
            return "sort=" + query.sort();
        }

        @UrlQueryDeclaration
        void declare(JpaUrlQuery.Builder<Order> urlQuery) {
            urlQuery.sortable(property("status"));
        }
    }

    @RestControllerAdvice
    static class ErrorHandler {

        @ExceptionHandler(UrlQueryException.class)
        ResponseEntity<String> handle(UrlQueryException exception) {
            return ResponseEntity.status(exception.status()).body(exception.parameter());
        }
    }

    static final class RepositoryOf<T> implements FactoryBean<T>, RepositoryFactoryInformation<Object, Object> {

        private final Class<T> type;
        private final Class<?> domainType;
        private final T instance;

        RepositoryOf(Class<T> type, Class<?> domainType, T instance) {
            this.type = type;
            this.domainType = domainType;
            this.instance = instance;
        }

        @Override
        public T getObject() {
            return instance;
        }

        @Override
        public Class<?> getObjectType() {
            return type;
        }

        @Override
        public RepositoryInformation getRepositoryInformation() {
            return (RepositoryInformation) Proxy.newProxyInstance(
                    getClass().getClassLoader(),
                    new Class<?>[] {RepositoryInformation.class},
                    (proxy, method, arguments) -> switch (method.getName()) {
                        case "getRepositoryInterface" -> type;
                        case "getDomainType" -> domainType;
                        case "getAlternativeDomainTypes" -> Set.of();
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        }

        @Override
        public EntityInformation<Object, Object> getEntityInformation() {
            throw new UnsupportedOperationException();
        }

        @Override
        public RepositoryFragmentsContributor getRepositoryFragmentsContributor() {
            throw new UnsupportedOperationException();
        }

        @Override
        public PersistentEntity<?, ?> getPersistentEntity() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<QueryMethod> getQueryMethods() {
            throw new UnsupportedOperationException();
        }
    }
}
