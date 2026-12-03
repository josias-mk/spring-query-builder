package com.example.northwind.employee;

import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.custom;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface EmployeeRepository extends JpaRepository<Employee, Integer>, JpaSpecificationExecutor<Employee> {

    default JpaUrlQuery<Employee> urlQuery() {
        Specification<Employee> noManager = (employee, query, cb) -> cb.isNull(employee.get("manager"));
        return JpaUrlQuery.of(Employee.class)
                .filterable(
                    bind("last_name"),
                    bind("manager", "manager.lastName"),
                    bind("territory", "territories.name"),
                    custom("no_manager", (Boolean none) -> none ? noManager : Specification.not(noManager)))
                .sortable(
                    bind("last_name"), 
                    bind("hire_date"))
                .includable(
                    bind("manager"), 
                    bind("subordinates"), 
                    bind("territories"))
                .defaultSort("last_name")
                .build();
    }
}
