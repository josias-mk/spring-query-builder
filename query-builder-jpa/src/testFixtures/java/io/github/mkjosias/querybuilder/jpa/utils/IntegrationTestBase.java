package io.github.mkjosias.querybuilder.jpa.utils;

import com.example.northwind.customer.Customer;
import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.support.SimpleJpaRepository;

public abstract class IntegrationTestBase {

    protected EntityManager entityManager;
    protected SimpleJpaRepository<Order, Integer> orders;
    protected SimpleJpaRepository<Customer, String> customers;

    @BeforeEach
    protected void openSession() {
        entityManager = Database.entityManager();
        orders = new SimpleJpaRepository<>(Order.class, entityManager);
        customers = new SimpleJpaRepository<>(Customer.class, entityManager);
        Database.clearMeasures();
    }

    @AfterEach
    protected void closeSession() {
        entityManager.close();
    }

    protected <T, ID> SimpleJpaRepository<T, ID> repository(Class<T> type) {
        return new SimpleJpaRepository<>(type, entityManager);
    }

    protected static <T> ParsedQuery<T> read(UrlQueryDeclaration<T> declaration, String... keysAndValues) {
        Map<String, List<String>> parameters = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            parameters.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return declaration.read(parameters);
    }

    protected static ParsedQuery<Order> order(String... keysAndValues) {
        return read(Queries.ORDERS, keysAndValues);
    }

    protected List<Integer> orderIds(String... keysAndValues) {
        ParsedQuery<Order> query = order(keysAndValues);
        return orderIdsOf(orders.findAll(Translator.of(query).filters(), Translator.of(query).sort()));
    }

    protected List<String> customerIds(String... keysAndValues) {
        ParsedQuery<Customer> query = read(Queries.CUSTOMERS, keysAndValues);
        return customers.findAll(Translator.of(query).filters(), Translator.of(query).sort()).stream().map(Customer::getId).toList();
    }

    protected Page<Order> orderPage(int number, int size, String... keysAndValues) {
        ParsedQuery<Order> query = order(keysAndValues);
        return orders.findAll(Translator.of(query).filters(), PageRequest.of(number, size, Translator.of(query).sort()));
    }

    protected static List<Integer> orderIdsOf(Collection<Order> orders) {
        return orders.stream().map(Order::getId).toList();
    }
}
