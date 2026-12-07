package com.example.northwind.customer;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class CustomerOrdersController {

    private final CustomerOrdersRepository customers;

    CustomerOrdersController(CustomerOrdersRepository customers) {
        this.customers = customers;
    }

    @GetMapping("/customers/with-orders")
    List<Map<String, Object>> withOrders(Query<Customer> query, Pageable pageable) {
        if (query.fields().stream().noneMatch(field -> field.name().equals("id"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fields must contain id");
        }
        return customers.read(query, pageable);
    }
}
