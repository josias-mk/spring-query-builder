package io.github.josiasmk.querybuilder.jpa.utils;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.annotations.SoftDelete;

@Entity
@SoftDelete
public class ShelfLabel {

    @Id
    private Integer id;

    private String name;

    protected ShelfLabel() {}

    public ShelfLabel(Integer id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
