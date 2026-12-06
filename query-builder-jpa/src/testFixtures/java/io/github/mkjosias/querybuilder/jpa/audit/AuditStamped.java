package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.MappedSuperclass;
import java.time.LocalDate;

@MappedSuperclass
public abstract class AuditStamped {

    LocalDate createdOn;
}
