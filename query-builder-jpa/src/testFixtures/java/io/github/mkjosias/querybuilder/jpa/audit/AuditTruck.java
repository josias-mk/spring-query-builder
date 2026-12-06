package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_truck")
public class AuditTruck extends AuditVehicle {

    Integer payload;

    protected AuditTruck() {}

    AuditTruck(Integer id, String brand, AuditGarage garage, Integer payload) {
        super(id, brand, garage);
        this.payload = payload;
    }
}
