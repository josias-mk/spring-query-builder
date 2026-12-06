package com.example.northwind.employee;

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
class EmployeeService {

    private final EmployeeRepository employees;

    EmployeeService(EmployeeRepository employees) {
        this.employees = employees;
    }

    Page<EmployeeResponse> search(ParsedQuery<Employee> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        return employees.findAll(Translator.of(query).filters(), pageRequest).map(employee -> EmployeeResponse.from(employee, query));
    }

    Optional<EmployeeResponse> find(int id, ParsedQuery<Employee> query) {
        Specification<Employee> thisOne = (employee, criteria, cb) -> cb.equal(employee.get("id"), id);
        return employees.findOne(Translator.of(query).filters().and(thisOne)).map(employee -> EmployeeResponse.from(employee, query));
    }
}
