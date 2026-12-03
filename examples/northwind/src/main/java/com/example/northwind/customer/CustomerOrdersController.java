package com.example.northwind.customer;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.computed.ComputedRelation;
import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Selection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CustomerOrdersController {

    private final EntityManager entityManager;

    CustomerOrdersController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @GetMapping("/customers/with-orders")
    List<Map<String, Object>> withOrders(JpaParsedQuery<Customer> query, Pageable pageable) {
        if (query.fields().stream().noneMatch(field -> field.name().equals("id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields must contain id");
        }
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Customer> root = cq.from(Customer.class);
        cq.select(cb.tuple(query.selections(root)))
                .where(query.where().toPredicate(root, cq, cb))
                .orderBy(query.orders(root, cb));
        List<Tuple> customers = entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList();
        boolean withOrders = query.includes().stream().anyMatch(include -> include.name().equals("orders"));
        Map<String, List<Map<String, Object>>> orders =
                withOrders ? ordersOf(query, customers.stream().map(row -> row.get("id", String.class)).toList()) : Map.of();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Tuple customer : customers) {
            Map<String, Object> row = row(customer, null);
            if (withOrders) {
                row.put("orders", orders.getOrDefault(customer.get("id", String.class), List.of()));
            }
            rows.add(row);
        }
        return rows;
    }

    private Map<String, List<Map<String, Object>>> ordersOf(JpaParsedQuery<Customer> query, List<String> customerIds) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> order = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>();
        selections.add(order.get("customer").get("id").alias("customer_id"));
        selections.add(order.get("id").alias("id"));
        for (ComputedRelation relation : query.computedRelations()) {
            if (relation.relation().equals("orders")) {
                selections.addAll(query.computedSelections(relation, order, cq, cb));
            }
        }
        cq.select(cb.tuple(selections))
                .where(order.get("customer").get("id").in(customerIds))
                .orderBy(cb.asc(order.get("id")));
        Map<String, List<Map<String, Object>>> byCustomer = new LinkedHashMap<>();
        for (Tuple tuple : entityManager.createQuery(cq).getResultList()) {
            byCustomer
                    .computeIfAbsent(tuple.get("customer_id", String.class), id -> new ArrayList<>())
                    .add(row(tuple, "customer_id"));
        }
        return byCustomer;
    }

    private static Map<String, Object> row(Tuple tuple, String skipped) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            if (!element.getAlias().equals(skipped)) {
                row.put(element.getAlias(), tuple.get(element.getAlias()));
            }
        }
        return row;
    }
}
