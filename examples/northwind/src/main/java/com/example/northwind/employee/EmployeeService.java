package com.example.northwind.employee;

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
class EmployeeService {

    private final EmployeeRepository employees;

    EmployeeService(EmployeeRepository employees) {
        this.employees = employees;
    }

    Page<EmployeeResponse> search(Query<Employee> query, Pageable pageable) {
        return employees.findAll(query.specification(), PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())).map(EmployeeResponse::from);
    }

    Optional<EmployeeResponse> find(int id, Query<Employee> query) {
        Specification<Employee> thisOne = (employee, criteria, cb) -> cb.equal(employee.get("id"), id);
        return employees.findOne(query.specification().and(thisOne)).map(EmployeeResponse::from);
    }
}
