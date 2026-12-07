package com.example.northwind.order;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderTotalsController {

    private final OrderService orders;

    OrderTotalsController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/orders/freight-by-customer")
    Map<String, BigDecimal> freightByCustomer(Query<Order> query) {
        return orders.freightByCustomer(query);
    }
}
