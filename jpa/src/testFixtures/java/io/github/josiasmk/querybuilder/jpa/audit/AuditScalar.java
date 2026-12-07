package io.github.josiasmk.querybuilder.jpa.audit;

import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Calendar;
import java.util.Currency;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import org.hibernate.annotations.Formula;
import org.hibernate.type.YesNoConverter;

@Entity
@Table(name = "audit_scalar")
public class AuditScalar {

    public enum Level { ALPHA, BETA, GAMMA }

    @Id
    Integer id;

    Boolean flag;
    Byte byteValue;
    Short shortValue;
    Integer intValue;
    Long longValue;
    BigInteger bigInteger;
    Double doubleValue;
    Float floatValue;
    BigDecimal decimalValue;
    Character letter;
    String text;

    @Lob
    String longText;

    char[] chars;
    byte[] bytes;
    Duration duration;
    Instant instant;
    LocalDate localDate;
    LocalDateTime dateTime;
    LocalTime localTime;
    OffsetDateTime offsetDateTime;
    OffsetTime offsetTime;
    ZonedDateTime zonedDateTime;
    ZoneOffset zoneOffset;
    TimeZone timeZone;
    Calendar calendar;
    java.util.Date utilDate;
    java.sql.Date sqlDate;
    java.sql.Time sqlTime;
    java.sql.Timestamp sqlTimestamp;
    Class<?> javaClass;
    Currency currency;
    Locale locale;
    UUID uuid;
    InetAddress address;

    @Enumerated(EnumType.STRING)
    Level level;

    @Enumerated(EnumType.ORDINAL)
    Level levelOrdinal;

    @Formula("int_value * 10")
    Integer tenTimes;

    @Convert(converter = MoneyConverter.class)
    Money price;

    @Convert(converter = YesNoConverter.class)
    Boolean active;

    protected AuditScalar() {}

    AuditScalar(Integer id) {
        this.id = id;
    }

    public Integer getId() {
        return id;
    }
}
