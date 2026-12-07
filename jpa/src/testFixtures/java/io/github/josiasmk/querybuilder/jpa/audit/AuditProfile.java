package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "audit_profile")
public class AuditProfile {

    @Id
    Integer id;

    @MapsId
    @OneToOne
    AuditOwner owner;

    String bio;

    protected AuditProfile() {}

    AuditProfile(AuditOwner owner, String bio) {
        this.owner = owner;
        this.bio = bio;
    }

    public Integer getId() {
        return id;
    }
}
