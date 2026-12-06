package com.example.northwind.order;

import io.github.mkjosias.querybuilder.ParsedQuery;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrderColumnsController {

    private final OrderColumnsRepository columns;

    OrderColumnsController(OrderColumnsRepository columns) {
        this.columns = columns;
    }

    @GetMapping("/orders/columns")
    List<Map<String, Object>> columns(ParsedQuery<Order> query, Pageable pageable) {
        return columns.read(query, pageable);
    }
}
