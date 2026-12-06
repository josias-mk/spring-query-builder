package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_item")
public class AuditItem {

    @Id
    Integer id;

    String code;

    String name;

    @ManyToOne
    AuditOwner owner;

    protected AuditItem() {}

    AuditItem(Integer id, String code, String name, AuditOwner owner) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.owner = owner;
    }

    public Integer getId() {
        return id;
    }
}
