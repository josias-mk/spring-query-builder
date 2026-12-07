package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_circle")
public class AuditCircle extends AuditShape {

    Integer radius;

    protected AuditCircle() {}

    AuditCircle(Integer id, String color, Integer radius) {
        super(id, color);
        this.radius = radius;
    }
}
