package com.example.northwind.order;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.data.jpa.domain.Specification;

class FreightTotalsImpl implements FreightTotals {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Map<String, BigDecimal> freightByCustomer(Specification<Order> where) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Tuple> cq = cb.createTupleQuery();
        Root<Order> root = cq.from(Order.class);
        cq.multiselect(root.get("customer").get("id").alias("customer"), cb.sum(root.<BigDecimal>get("freight")).alias("total"))
                .where(where.toPredicate(root, cq, cb))
                .groupBy(root.get("customer").get("id"));
        Map<String, BigDecimal> totals = new TreeMap<>();
        for (Tuple row : entityManager.createQuery(cq).getResultList()) {
            totals.put(row.get("customer", String.class), row.get("total", BigDecimal.class));
        }
        return totals;
    }
}
