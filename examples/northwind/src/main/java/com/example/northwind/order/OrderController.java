package com.example.northwind.order;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderController {

    private final OrderRepository orders;

    OrderController(OrderRepository orders) {
        this.orders = orders;
    }

    @GetMapping("/orders")
    Page<OrderResponse> index(JpaParsedQuery<Order> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
        return orders.findAll(query.where(), pageRequest).map(OrderResponse::from);
    }

    @GetMapping("/orders/{id}")
    ResponseEntity<OrderResponse> show(@PathVariable int id, JpaParsedQuery<Order> query) {
        Specification<Order> thisOne = (order, criteria, cb) -> cb.equal(order.get("id"), id);
        return orders.findOne(query.where().and(thisOne))
                .map(OrderResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
