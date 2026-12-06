package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Column;
import jakarta.persistence.ConstraintMode;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapKey;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.Any;
import org.hibernate.annotations.AnyDiscriminator;
import org.hibernate.annotations.AnyDiscriminatorValue;
import org.hibernate.annotations.AnyKeyJavaClass;
import org.hibernate.annotations.NotFound;
import org.hibernate.annotations.NotFoundAction;

@Entity
@Table(name = "audit_owner")
public class AuditOwner {

    @Id
    Integer id;

    String name;

    @OneToOne(mappedBy = "owner", fetch = FetchType.LAZY)
    AuditProfile profile;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "badge_id")
    AuditBadge badge;

    @OneToMany
    @JoinTable(name = "audit_owner_notes", joinColumns = @JoinColumn(name = "owner_id"),
            inverseJoinColumns = @JoinColumn(name = "note_id"))
    List<AuditNote> notes = new ArrayList<>();

    @OneToMany(mappedBy = "owner")
    @MapKey(name = "code")
    Map<String, AuditItem> items = new HashMap<>();

    @ManyToOne
    @NotFound(action = NotFoundAction.IGNORE)
    @JoinColumn(name = "ghost_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    AuditBadge ghost;

    @Any
    @AnyKeyJavaClass(Integer.class)
    @AnyDiscriminator(DiscriminatorType.STRING)
    @AnyDiscriminatorValue(discriminator = "B", entity = AuditBadge.class)
    @AnyDiscriminatorValue(discriminator = "N", entity = AuditNote.class)
    @Column(name = "target_type")
    @JoinColumn(name = "target_id")
    Object target;

    protected AuditOwner() {}

    AuditOwner(Integer id, String name) {
        this.id = id;
        this.name = name;
    }

    public Integer getId() {
        return id;
    }
}
