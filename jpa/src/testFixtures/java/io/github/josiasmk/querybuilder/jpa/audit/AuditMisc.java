package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.sql.Blob;
import java.sql.Clob;
import java.time.OffsetDateTime;
import org.hibernate.annotations.ColumnTransformer;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JoinFormula;
import org.hibernate.annotations.TimeZoneStorage;
import org.hibernate.annotations.TimeZoneStorageType;

@Entity
@Table(name = "audit_misc")
public class AuditMisc {

    @Embeddable
    @DiscriminatorValue("closed")
    public static class ClosedRange extends Range {

        Integer step;

        protected ClosedRange() {}

        ClosedRange(Integer low, Integer high, Integer step) {
            super(low, high);
            this.step = step;
        }
    }

    @Embeddable
    @DiscriminatorColumn(name = "range_kind")
    @DiscriminatorValue("open")
    public static class Range {

        Integer low;

        @Column(name = "range_high")
        Integer high;

        protected Range() {}

        Range(Integer low, Integer high) {
            this.low = low;
            this.high = high;
        }
    }

    @Id
    Integer id;

    @Version
    Long version;

    @ColumnTransformer(read = "upper(code)", write = "lower(?)")
    String code;

    @TimeZoneStorage(TimeZoneStorageType.COLUMN)
    OffsetDateTime stamp;

    Clob clobValue;

    Blob blobValue;

    Integer badgeNumber;

    @ManyToOne
    @JoinFormula("badge_number")
    AuditBadge badge;

    @Embedded
    Range range;

    @ManyToOne
    AuditFrozen frozen;

    protected AuditMisc() {}

    AuditMisc(Integer id, String code, OffsetDateTime stamp, Integer badgeNumber, Range range, AuditFrozen frozen) {
        this.id = id;
        this.code = code;
        this.stamp = stamp;
        this.badgeNumber = badgeNumber;
        this.range = range;
        this.frozen = frozen;
    }

    public Integer getId() {
        return id;
    }

    @Entity
    @Table(name = "audit_frozen")
    @Immutable
    public static class AuditFrozen {

        @Id
        Integer id;

        String label;

        protected AuditFrozen() {}

        AuditFrozen(Integer id, String label) {
            this.id = id;
            this.label = label;
        }
    }
}
