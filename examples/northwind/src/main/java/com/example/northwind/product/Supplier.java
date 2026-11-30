package com.example.northwind.product;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "suppliers")
public class Supplier {

    @Id
    private Integer id;

    private String companyName;

    private String country;

    @ElementCollection
    @CollectionTable(name = "supplier_certifications", joinColumns = @JoinColumn(name = "supplier_id"))
    @Column(name = "certification")
    private Set<String> certifications = new LinkedHashSet<>();

    protected Supplier() {}

    public Set<String> getCertifications() {
        return certifications;
    }

    public Integer getId() {
        return id;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getCountry() {
        return country;
    }
}
