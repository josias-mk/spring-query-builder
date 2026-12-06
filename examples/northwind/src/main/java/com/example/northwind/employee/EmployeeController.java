package com.example.northwind.employee;

import io.github.mkjosias.querybuilder.ParsedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class EmployeeController {

    private final EmployeeService employees;

    EmployeeController(EmployeeService employees) {
        this.employees = employees;
    }

    @GetMapping("/employees")
    Page<EmployeeResponse> index(ParsedQuery<Employee> query, Pageable pageable) {
        return employees.search(query, pageable);
    }

    @GetMapping("/employees/{id}")
    ResponseEntity<EmployeeResponse> show(@PathVariable int id, ParsedQuery<Employee> query) {
        return employees.find(id, query).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
