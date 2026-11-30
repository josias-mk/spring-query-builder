package com.example.northwind.product;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("PERISHABLE")
public class PerishableProduct extends Product {

    private Integer shelfLifeDays;

    protected PerishableProduct() {}

    public Integer getShelfLifeDays() {
        return shelfLifeDays;
    }
}
