package com.example.northwind.employee;

import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.Jpa.custom;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface EmployeeRepository extends JpaRepository<Employee, Integer>, JpaSpecificationExecutor<Employee> {

    default UrlQueryDeclaration<Employee> urlQuery() {
        Specification<Employee> noManager = (employee, query, cb) -> cb.isNull(employee.get("manager"));
        return UrlQuery.of(Jpa.model(Employee.class))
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
