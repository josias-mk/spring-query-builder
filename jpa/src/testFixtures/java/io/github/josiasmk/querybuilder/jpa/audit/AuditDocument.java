package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;

@Entity
@Table(name = "audit_document")
public class AuditDocument extends AuditStamped {

    @Id
    Integer id;

    String title;

    protected AuditDocument() {}

    AuditDocument(Integer id, String title, LocalDate createdOn) {
        this.id = id;
        this.title = title;
        this.createdOn = createdOn;
    }

    public Integer getId() {
        return id;
    }
}
