package io.github.josiasmk.querybuilder.web;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.josiasmk.querybuilder.Declaration;
import io.github.josiasmk.querybuilder.error.QueryException;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryParts;
import io.github.josiasmk.querybuilder.jpa.Translator;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import io.github.josiasmk.querybuilder.web.model.Order;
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

class QueryRepositoryDeclarationTests {

    private final List<AnnotationConfigWebApplicationContext> contexts = new ArrayList<>();

    @AfterEach
    void close() {
        contexts.forEach(AnnotationConfigWebApplicationContext::close);
    }

    @Test
    void theDeclarationMethodOfTheRepositoryDeclaresTheQuery() throws Exception {
        MockMvc mvc = mvc(Single.class);
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=total: ASC, NULLS_LAST"));
        mvc.perform(get("/orders").param("sort", "status"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("sort=status"));
    }

    @Test
    void anAnnotatedMethodOfTheRepositoryDeclaresANamedQuery() throws Exception {
        MockMvc mvc = mvc(Single.class);
        mvc.perform(get("/partner/orders").param("sort", "placed_at"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=placedAt: ASC, NULLS_LAST"));
        mvc.perform(get("/partner/orders").param("sort", "total"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aNamedDeclarationAbsentFromTheRepositoryStopsTheStartupWithTheEndpoint() {
        assertThatThrownBy(() -> mvc(Unknown.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("UnknownController.unknown()")
                .hasMessageContaining("no declaration named 'nope'")
                .hasMessageContaining(Order.class.getName());
    }

    @Test
    void ofTwoRepositoriesForOneEntityThePrimaryOneDeclaresTheQuery() throws Exception {
        MockMvc mvc = mvc(PrimaryAmongTwo.class);
        mvc.perform(get("/orders").param("sort", "status"))
                .andExpect(status().isOk())
                .andExpect(content().string("sort=status: ASC, NULLS_LAST"));
        mvc.perform(get("/orders").param("sort", "total"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void twoRepositoriesWithADeclarationMethodForOneEntityWithoutPrimaryStopTheStartup() {
        assertThatThrownBy(() -> mvc(FirstAmongTwo.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("two repositories for")
                .hasMessageContaining("orders")
                .hasMessageContaining("auditOrders")
                .hasMessageContaining("@Primary");
    }

    @Test
    void aMethodNamedLikeTheParameterWithoutTheAnnotationIsNotADeclaration() {
        assertThatThrownBy(() -> mvc(Audit.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AuditController.audit()")
                .hasMessageContaining("no declaration named 'audit'");
    }

    @Test
    void twoDeclarationsWithoutNameForOneEntityStopTheStartup() {
        assertThatThrownBy(() -> mvc(ControllerAndRepository.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("two declarations without name for " + Order.class.getName())
                .hasMessageContaining("declare()")
                .hasMessageContaining("orders.declaration()");
    }

    @Test
    void twoDeclarationsWithTheSameNameForOneEntityStopTheStartup() {
        assertThatThrownBy(() -> mvc(SameNameTwice.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("two declarations named 'partner' for " + Order.class.getName());
    }

    @Test
    void aDeclarationThatCannotBeBuiltStopsTheStartupWithItsMethod() {
        assertThatThrownBy(() -> mvc(BrokenDeclaration.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("broken()")
                .hasMessageContaining("filter declared twice: status");
    }

    @Test
    void anAnnotatedMethodThatTakesAnArgumentStopsTheStartup() {
        assertThatThrownBy(() -> mvc(MethodWithArgument.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("withArgument()")
                .hasMessageContaining("must take no argument and return a QueryDeclaration");
    }

    @Test
    void aRepositoryMethodThatDoesNotReturnADeclarationMethodIsNotADeclaration() {
        assertThatThrownBy(() -> mvc(WrongReturnType.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("OrdersController.orders()")
                .hasMessageContaining("no declaration named ''");
    }

    @Test
    void aParameterOfAnotherToolStopsTheStartupWithTheEndpoint() {
        assertThatThrownBy(() -> mvc(WrongTool.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ForeignController.foreign()")
                .hasMessageContaining("the declaration is written for io.github.josiasmk.querybuilder.jpa.Query")
                .hasMessageContaining("but the parameter is a io.github.josiasmk.querybuilder.web.QueryRepositoryDeclarationTests$ForeignQuery");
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

        default QueryDeclaration<Order, ?> declaration() {
            return QueryDeclaration.of(Jpa.model(Order.class)).sortables(bind("total")).build();
        }

        @Declaration("partner")
        default QueryDeclaration<Order, ?> partner() {
            return QueryDeclaration.of(Jpa.model(Order.class)).sortables(bind("placed_at")).build();
        }

        default QueryDeclaration<Order, ?> audit() {
            return QueryDeclaration.of(Jpa.model(Order.class)).sortables(bind("status")).build();
        }
    }

    interface AuditOrderRepository {

        default QueryDeclaration<Order, ?> declaration() {
            return QueryDeclaration.of(Jpa.model(Order.class)).sortables(bind("status")).build();
        }
    }

    interface WrongReturnTypeRepository {

        default String declaration() {
            return "not a declaration";
        }
    }

    @Configuration
    @EnableWebMvc
    @Import(QueryWebConfiguration.class)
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
    @Import(Single.class)
    static class SameNameTwice {

        @Bean
        PartnerDeclaration partnerDeclaration() {
            return new PartnerDeclaration();
        }
    }

    @Configuration
    @Import(Web.class)
    static class WrongTool {

        @Bean
        ForeignController controller() {
            return new ForeignController();
        }

        @Bean
        RepositoryOf<OrderRepository> orders() {
            return new RepositoryOf<>(OrderRepository.class, Order.class, new OrderRepository() {});
        }
    }

    @RestController
    static class ForeignController {

        @GetMapping("/foreign")
        String foreign(ForeignQuery<Order> query) {
            return "foreign";
        }
    }

    static final class ForeignQuery<T> extends BaseQuery<T> {

        ForeignQuery(QueryParts<T> parts) {
            super(parts);
        }
    }

    @Configuration
    @Import(Web.class)
    static class BrokenDeclaration {

        @Bean
        Broken broken() {
            return new Broken();
        }
    }

    @Configuration
    @Import(Web.class)
    static class MethodWithArgument {

        @Bean
        WithArgument withArgument() {
            return new WithArgument();
        }
    }

    static class PartnerDeclaration {

        @Declaration("partner")
        QueryDeclaration<Order, ?> partner() {
            return QueryDeclaration.of(Jpa.model(Order.class)).sortables(bind("total")).build();
        }
    }

    static class Broken {

        @Declaration("broken")
        QueryDeclaration<Order, ?> broken() {
            return QueryDeclaration.of(Jpa.model(Order.class))
                    .filterables(
                            bind("status"),
                            bind("status", "total"))
                    .build();
        }
    }

    static class WithArgument {

        @Declaration("with_argument")
        QueryDeclaration<Order, ?> withArgument(String name) {
            return QueryDeclaration.of(Jpa.model(Order.class)).sortables(bind(name)).build();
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
        OrdersController controller() {
            return new OrdersController();
        }

        @Bean
        RepositoryOf<WrongReturnTypeRepository> orders() {
            return new RepositoryOf<>(WrongReturnTypeRepository.class, Order.class, new WrongReturnTypeRepository() {});
        }
    }

    @RestController
    static class Controller {

        @GetMapping("/orders")
        String orders(BaseQuery<Order> query) {
            return "sort=" + Translator.of(query).sort();
        }

        @GetMapping("/partner/orders")
        String partner(@Declaration("partner") BaseQuery<Order> query) {
            return "sort=" + Translator.of(query).sort();
        }
    }

    @RestController
    static class OrdersController {

        @GetMapping("/orders")
        String orders(BaseQuery<Order> query) {
            return "sort=" + Translator.of(query).sort();
        }
    }

    @RestController
    static class UnknownController {

        @GetMapping("/unknown/orders")
        String unknown(@Declaration("nope") BaseQuery<Order> query) {
            return "sort=" + Translator.of(query).sort();
        }
    }

    @RestController
    static class AuditController {

        @GetMapping("/audit/orders")
        String audit(@Declaration("audit") BaseQuery<Order> query) {
            return "sort=" + Translator.of(query).sort();
        }
    }

    @Configuration
    @Import(Single.class)
    static class Unknown {

        @Bean
        UnknownController unknownController() {
            return new UnknownController();
        }
    }

    @Configuration
    @Import(Single.class)
    static class Audit {

        @Bean
        AuditController auditController() {
            return new AuditController();
        }
    }

    @RestController
    static class DeclaringController {

        @GetMapping("/orders")
        String orders(BaseQuery<Order> query) {
            return "sort=" + Translator.of(query).sort();
        }

        @Declaration
        QueryDeclaration<Order, ?> declare() {
            return QueryDeclaration.of(Jpa.model(Order.class)).sortables(bind("status")).build();
        }
    }

    @RestControllerAdvice
    static class ErrorHandler {

        @ExceptionHandler(QueryException.class)
        ResponseEntity<String> handle(QueryException exception) {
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
