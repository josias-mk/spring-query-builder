package com.example.northwind.employee;

import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface EmployeeRepository extends JpaRepository<Employee, Integer>, JpaSpecificationExecutor<Employee> {

    default QueryDeclaration<Employee, Query<Employee>> declaration() {
        Specification<Employee> noManager = (employee, query, cb) -> cb.isNull(employee.get("manager"));
        return QueryDeclaration.of(Jpa.model(Employee.class))
                .filterables(
                    bind("last_name"),
                    bind("manager", "manager.lastName"),
                    bind("territory", "territories.name"),
                    custom("no_manager", (Boolean none) -> none ? noManager : Specification.not(noManager)))
                .sortables(
                    bind("last_name"), 
                    bind("hire_date"))
                .includables(
                    bind("manager"), 
                    bind("subordinates"), 
                    bind("territories"))
                .defaultSort("last_name")
                .build();
    }
}
