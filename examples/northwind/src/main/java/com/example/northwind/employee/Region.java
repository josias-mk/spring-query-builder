package com.example.northwind.employee;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "regions")
public class Region {

    @Id
    private Integer id;

    private String name;

    protected Region() {}

    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
