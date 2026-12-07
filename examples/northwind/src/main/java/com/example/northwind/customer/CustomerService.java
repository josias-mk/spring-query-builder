package com.example.northwind.customer;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class CustomerService {

    private final CustomerRepository customers;

    CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    Page<CustomerResponse> search(Query<Customer> query, Pageable pageable) {
        return customers.findAll(query.specification(), PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())).map(CustomerResponse::from);
    }

    Optional<CustomerResponse> find(String id, Query<Customer> query) {
        Specification<Customer> thisOne = (customer, criteria, cb) -> cb.equal(customer.get("id"), id);
        return customers.findOne(query.specification().and(thisOne)).map(CustomerResponse::from);
    }
}
