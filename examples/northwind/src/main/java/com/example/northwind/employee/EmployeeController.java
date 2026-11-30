package com.example.northwind.employee;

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
class EmployeeController {

    private final EmployeeRepository employees;

    EmployeeController(EmployeeRepository employees) {
        this.employees = employees;
    }

    @GetMapping("/employees")
    Page<EmployeeResponse> index(JpaParsedQuery<Employee> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
        return employees.findAll(query.where(), pageRequest).map(EmployeeResponse::from);
    }

    @GetMapping("/employees/{id}")
    ResponseEntity<EmployeeResponse> show(@PathVariable int id, JpaParsedQuery<Employee> query) {
        Specification<Employee> thisOne = (employee, criteria, cb) -> cb.equal(employee.get("id"), id);
        return employees.findOne(query.where().and(thisOne))
                .map(EmployeeResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
