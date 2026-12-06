package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_vehicle")
@Inheritance(strategy = InheritanceType.JOINED)
public class AuditVehicle {

    @Id
    Integer id;

    String brand;

    @ManyToOne
    AuditGarage garage;

    protected AuditVehicle() {}

    AuditVehicle(Integer id, String brand, AuditGarage garage) {
        this.id = id;
        this.brand = brand;
        this.garage = garage;
    }

    public Integer getId() {
        return id;
    }
}
