package com.example.northwind.order;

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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class OrderColumnsController {

    private final EntityManager entityManager;

    OrderColumnsController(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    @GetMapping("/orders/columns")
    List<Map<String, Object>> columns(JpaParsedQuery<Order> query, Pageable pageable) {
        if (query.fields().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields is required");
        }
        return query.withHibernateFilters(entityManager, () -> read(query, pageable));
    }

    private List<Map<String, Object>> read(JpaParsedQuery<Order> query, Pageable pageable) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        List<Selection<?>> selections = new ArrayList<>(query.selections(root));
        selections.addAll(query.computedSelections(root, cq, cb));
        cq.select(cb.tuple(selections))
                .where(query.where().toPredicate(root, cq, cb))
                .orderBy(query.orders(root, cb));
        return entityManager.createQuery(cq)
                .setFirstResult((int) pageable.getOffset())
                .setMaxResults(pageable.getPageSize())
                .getResultList()
                .stream()
                .map(OrderColumnsController::row)
                .toList();
    }

    private static Map<String, Object> row(Tuple tuple) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (TupleElement<?> element : tuple.getElements()) {
            row.put(element.getAlias(), tuple.get(element.getAlias()));
        }
        return row;
    }
}
