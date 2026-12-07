package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_badge")
public class AuditBadge {

    @Id
    Integer id;

    String code;

    protected AuditBadge() {}

    AuditBadge(Integer id, String code) {
        this.id = id;
        this.code = code;
    }

    public Integer getId() {
        return id;
    }
}
