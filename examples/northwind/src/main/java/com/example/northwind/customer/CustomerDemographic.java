package com.example.northwind.customer;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "customer_demographics")
public class CustomerDemographic {

    @Id
    private String id;

    private String description;

    @ManyToMany(mappedBy = "demographics")
    private Set<Customer> customers = new LinkedHashSet<>();

    protected CustomerDemographic() {}

    public String getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public Set<Customer> getCustomers() {
        return customers;
    }
}
