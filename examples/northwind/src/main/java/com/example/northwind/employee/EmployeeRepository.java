package com.example.northwind.employee;

import static io.github.mkjosias.querybuilder.condition.Conditions.field;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.rule;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.byCondition;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface EmployeeRepository extends JpaRepository<Employee, Integer>, JpaSpecificationExecutor<Employee> {

    default JpaUrlQuery<Employee> urlQuery() {
        return JpaUrlQuery.of(Employee.class)
                .filterable(
                    property("last_name"),
                    property("manager", "manager.lastName"),
                    property("territory", "territories.name"),
                    rule("no_manager", byCondition((raw, conversion) -> field(Employee::getManager).isEmpty())))
                .sortable(
                    property("last_name"), 
                    property("hire_date"))
                .includable(
                    property("manager"), 
                    property("subordinates"), 
                    property("territories"))
                .defaultSort("last_name")
                .build();
    }
}
