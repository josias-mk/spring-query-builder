package io.github.mkjosias.querybuilder.jpa.utils;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
public class Shelf {

    @Id
    private Integer id;

    @OneToMany(cascade = CascadeType.PERSIST)
    @JoinColumn(name = "shelf_id")
    private List<ShelfItem> items = new ArrayList<>();

    @OneToMany(cascade = CascadeType.PERSIST)
    @JoinColumn(name = "shelf_id")
    private Set<ShelfLabel> labels = new LinkedHashSet<>();

    protected Shelf() {}

    public Shelf(Integer id) {
        this.id = id;
    }

    public Integer getId() {
        return id;
    }

    public List<ShelfItem> getItems() {
        return items;
    }

    public Set<ShelfLabel> getLabels() {
        return labels;
    }
}
