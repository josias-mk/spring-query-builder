package io.github.josiasmk.querybuilder.jpa.utils;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.annotations.SQLRestriction;

@Entity
@SQLRestriction("removed = false")
public class ShelfItem {

    @Id
    private Integer id;

    private String name;

    private boolean removed;

    protected ShelfItem() {}

    public ShelfItem(Integer id, String name, boolean removed) {
        this.id = id;
        this.name = name;
        this.removed = removed;
    }

    public String getName() {
        return name;
    }

    public boolean isRemoved() {
        return removed;
    }
}
