package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_note")
public class AuditNote {

    @Id
    Integer id;

    String body;

    protected AuditNote() {}

    AuditNote(Integer id, String body) {
        this.id = id;
        this.body = body;
    }

    public Integer getId() {
        return id;
    }
}
