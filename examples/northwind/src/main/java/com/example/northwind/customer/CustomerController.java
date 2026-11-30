package com.example.northwind.customer;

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
class CustomerController {

    private final CustomerRepository customers;

    CustomerController(CustomerRepository customers) {
        this.customers = customers;
    }

    @GetMapping("/customers")
    Page<CustomerResponse> index(JpaParsedQuery<Customer> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
        return customers.findAll(query.where(), pageRequest).map(CustomerResponse::from);
    }

    @GetMapping("/customers/{id}")
    ResponseEntity<CustomerResponse> show(@PathVariable String id, JpaParsedQuery<Customer> query) {
        Specification<Customer> thisOne = (customer, criteria, cb) -> cb.equal(customer.get("id"), id);
        return customers.findOne(query.where().and(thisOne))
                .map(CustomerResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
