package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_square")
public class AuditSquare extends AuditShape {

    Integer side;

    protected AuditSquare() {}

    AuditSquare(Integer id, String color, Integer side) {
        super(id, color);
        this.side = side;
    }
}
