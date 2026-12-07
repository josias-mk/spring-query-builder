package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_car")
public class AuditCar extends AuditVehicle {

    Integer doors;

    protected AuditCar() {}

    AuditCar(Integer id, String brand, AuditGarage garage, Integer doors) {
        super(id, brand, garage);
        this.doors = doors;
    }
}
