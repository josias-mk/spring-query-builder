package com.example.northwind.customer;

import io.github.mkjosias.querybuilder.ParsedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CustomerController {

    private final CustomerService customers;

    CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @GetMapping("/customers")
    Page<CustomerResponse> index(ParsedQuery<Customer> query, Pageable pageable) {
        return customers.search(query, pageable);
    }

    @GetMapping("/customers/{id}")
    ResponseEntity<CustomerResponse> show(@PathVariable String id, ParsedQuery<Customer> query) {
        return customers.find(id, query).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
