package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedSet;
import java.util.TreeSet;
import org.hibernate.annotations.SortNatural;

@Entity
@Table(name = "audit_holder")
public class AuditHolder {

    @Embeddable
    public static class Point {

        Integer x;
        Integer y;

        protected Point() {}

        Point(Integer x, Integer y) {
            this.x = x;
            this.y = y;
        }
    }

    @Embeddable
    public static class Size {

        Integer width;

        @Embedded
        @AttributeOverride(name = "x", column = @Column(name = "corner_x"))
        @AttributeOverride(name = "y", column = @Column(name = "corner_y"))
        Point corner;

        protected Size() {}

        Size(Integer width, Point corner) {
            this.width = width;
            this.corner = corner;
        }
    }

    @Id
    Integer id;

    @Embedded
    Size size;

    @ElementCollection
    @CollectionTable(name = "audit_holder_points")
    List<Point> points = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "audit_holder_attributes")
    @MapKeyColumn(name = "attr_key")
    @Column(name = "attr_value")
    Map<String, String> attributes = new HashMap<>();

    @ElementCollection
    @CollectionTable(name = "audit_holder_ordered")
    @OrderColumn(name = "position")
    @Column(name = "tag")
    List<String> orderedTags = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "audit_holder_sorted")
    @SortNatural
    @Column(name = "tag")
    SortedSet<String> sortedTags = new TreeSet<>();

    protected AuditHolder() {}

    AuditHolder(Integer id, Size size) {
        this.id = id;
        this.size = size;
    }

    public Integer getId() {
        return id;
    }
}
