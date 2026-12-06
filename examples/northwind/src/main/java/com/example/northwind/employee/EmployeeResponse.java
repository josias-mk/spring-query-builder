package com.example.northwind.employee;

import io.github.mkjosias.querybuilder.ParsedQuery;
import java.util.List;

record EmployeeResponse(
        Integer id,
        String lastName,
        String firstName,
        String title,
        Colleague manager,
        List<Colleague> subordinates,
        List<String> territories) {

    static EmployeeResponse from(Employee employee, ParsedQuery<Employee> query) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getLastName(),
                employee.getFirstName(),
                employee.getTitle(),
                query.includes("manager") && employee.getManager() != null
                        ? Colleague.from(employee.getManager())
                        : null,
                query.includes("subordinates")
                        ? employee.getSubordinates().stream().map(Colleague::from).toList()
                        : null,
                query.includes("territories")
                        ? employee.getTerritories().stream().map(Territory::getName).toList()
                        : null);
    }

    record Colleague(Integer id, String lastName) {

        static Colleague from(Employee employee) {
            return new Colleague(employee.getId(), employee.getLastName());
        }
    }
}
