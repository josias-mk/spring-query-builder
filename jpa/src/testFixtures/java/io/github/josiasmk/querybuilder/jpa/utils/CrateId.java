package io.github.josiasmk.querybuilder.jpa.utils;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class CrateId implements Serializable {

    private String warehouse;

    private Integer slot;

    protected CrateId() {}

    public CrateId(String warehouse, Integer slot) {
        this.warehouse = warehouse;
        this.slot = slot;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CrateId id && Objects.equals(warehouse, id.warehouse) && Objects.equals(slot, id.slot);
    }

    @Override
    public int hashCode() {
        return Objects.hash(warehouse, slot);
    }
}
