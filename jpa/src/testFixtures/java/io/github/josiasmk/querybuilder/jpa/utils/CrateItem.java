package io.github.josiasmk.querybuilder.jpa.utils;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class CrateItem {

    @Id
    private Integer id;

    private String name;

    protected CrateItem() {}

    public CrateItem(Integer id, String name) {
        this.id = id;
        this.name = name;
    }

    public String name() {
        return name;
    }
}
