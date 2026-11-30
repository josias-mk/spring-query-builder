package com.example.northwind.employee;

import java.util.List;
import org.hibernate.Hibernate;

record EmployeeResponse(
        Integer id,
        String lastName,
        String firstName,
        String title,
        Colleague manager,
        List<Colleague> subordinates,
        List<String> territories) {

    static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getLastName(),
                employee.getFirstName(),
                employee.getTitle(),
                Hibernate.isInitialized(employee.getManager()) && employee.getManager() != null
                        ? Colleague.from(employee.getManager())
                        : null,
                Hibernate.isInitialized(employee.getSubordinates())
                        ? employee.getSubordinates().stream().map(Colleague::from).toList()
                        : null,
                Hibernate.isInitialized(employee.getTerritories())
                        ? employee.getTerritories().stream().map(Territory::getName).toList()
                        : null);
    }

    record Colleague(Integer id, String lastName) {

        static Colleague from(Employee employee) {
            return new Colleague(employee.getId(), employee.getLastName());
        }
    }
}
