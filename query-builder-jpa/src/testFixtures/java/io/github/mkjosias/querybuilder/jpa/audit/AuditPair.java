package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "audit_pair")
@IdClass(AuditPair.Key.class)
public class AuditPair {

    public static class Key implements Serializable {

        private static final long serialVersionUID = 1L;

        Integer leftPart;
        Integer rightPart;

        public Key() {}

        Key(Integer leftPart, Integer rightPart) {
            this.leftPart = leftPart;
            this.rightPart = rightPart;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(leftPart, key.leftPart) && Objects.equals(rightPart, key.rightPart);
        }

        @Override
        public int hashCode() {
            return Objects.hash(leftPart, rightPart);
        }

        @Override
        public String toString() {
            return leftPart + "-" + rightPart;
        }
    }

    @Id
    Integer leftPart;

    @Id
    Integer rightPart;

    String label;

    protected AuditPair() {}

    AuditPair(Integer leftPart, Integer rightPart, String label) {
        this.leftPart = leftPart;
        this.rightPart = rightPart;
        this.label = label;
    }
}
