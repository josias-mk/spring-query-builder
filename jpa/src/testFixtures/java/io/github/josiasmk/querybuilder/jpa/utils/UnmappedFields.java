package io.github.josiasmk.querybuilder.jpa.utils;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Transient;
import org.hibernate.annotations.FilterDef;

@Entity
@FilterDef(name = "withoutParameter", defaultCondition = "1 = 1")
public class UnmappedFields {

    @Id
    private Integer id;

    private String saved;

    @Transient
    private String note;

    protected UnmappedFields() {}

    public Integer getId() {
        return id;
    }

    public String getSaved() {
        return saved;
    }

    public String getNote() {
        return note;
    }

    public String getLabel() {
        return "label-" + id;
    }
}
