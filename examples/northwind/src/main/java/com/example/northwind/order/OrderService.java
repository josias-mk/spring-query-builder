package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class OrderService {

    private final OrderRepository orders;

    OrderService(OrderRepository orders) {
        this.orders = orders;
    }

    Page<OrderResponse> search(Query<Order> query, Pageable pageable) {
        return orders.findAll(query.specification(), PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())).map(OrderResponse::from);
    }

    Optional<OrderResponse> find(int id, Query<Order> query) {
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(query.specification().and(thisOne)).map(OrderResponse::from);
    }

    Map<String, BigDecimal> freightByCustomer(Query<Order> query) {
        return orders.freightByCustomer(query.specification());
    }
}
