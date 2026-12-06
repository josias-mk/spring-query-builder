package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "audit_garage")
public class AuditGarage {

    @Id
    Integer id;

    @OneToMany(mappedBy = "garage")
    List<AuditVehicle> vehicles = new ArrayList<>();

    protected AuditGarage() {}

    AuditGarage(Integer id) {
        this.id = id;
    }

    public Integer getId() {
        return id;
    }
}
