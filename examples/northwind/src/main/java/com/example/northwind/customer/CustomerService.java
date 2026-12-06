package com.example.northwind.customer;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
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

    Page<CustomerResponse> search(ParsedQuery<Customer> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        return customers.findAll(Translator.of(query).filters(), pageRequest).map(customer -> CustomerResponse.from(customer, query));
    }

    Optional<CustomerResponse> find(String id, ParsedQuery<Customer> query) {
        Specification<Customer> thisOne = (customer, criteria, cb) -> cb.equal(customer.get("id"), id);
        return customers.findOne(Translator.of(query).filters().and(thisOne)).map(customer -> CustomerResponse.from(customer, query));
    }
}
