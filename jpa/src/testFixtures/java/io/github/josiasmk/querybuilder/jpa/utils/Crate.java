package io.github.josiasmk.querybuilder.jpa.utils;

import jakarta.persistence.CascadeType;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.OneToMany;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
public class Crate {

    @EmbeddedId
    private CrateId id;

    @OneToMany(cascade = CascadeType.PERSIST)
    @JoinColumns({
        @JoinColumn(name = "crate_warehouse", referencedColumnName = "warehouse"),
        @JoinColumn(name = "crate_slot", referencedColumnName = "slot")
    })
    private List<CrateItem> items = new ArrayList<>();

    @ElementCollection
    private Set<String> tags = new LinkedHashSet<>();

    protected Crate() {}

    public Crate(String warehouse, Integer slot) {
        this.id = new CrateId(warehouse, slot);
    }

    public List<CrateItem> items() {
        return items;
    }

    public Set<String> tags() {
        return tags;
    }
}
