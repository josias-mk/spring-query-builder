package io.github.mkjosias.querybuilder.jpa.audit;

import jakarta.persistence.Convert;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "audit_stored")
public class AuditStored {

    @Embeddable
    public static class Dims {

        Integer width;
        Integer height;

        protected Dims() {}

        Dims(Integer width, Integer height) {
            this.width = width;
            this.height = height;
        }
    }

    @Id
    Integer id;

    @JdbcTypeCode(SqlTypes.JSON)
    List<String> jsonList;

    @JdbcTypeCode(SqlTypes.JSON)
    Map<String, Object> jsonMap;

    @Embedded
    @JdbcTypeCode(SqlTypes.JSON)
    Dims jsonDims;

    String[] valueArray;

    List<String> basicList;

    @Convert(converter = CsvConverter.class)
    List<String> csvList;

    protected AuditStored() {}

    AuditStored(Integer id, List<String> values, Map<String, Object> map, Dims dims) {
        this.id = id;
        this.jsonList = values;
        this.jsonMap = map;
        this.jsonDims = dims;
        this.valueArray = values == null ? null : values.toArray(String[]::new);
        this.basicList = values;
        this.csvList = values;
    }

    public Integer getId() {
        return id;
    }
}
