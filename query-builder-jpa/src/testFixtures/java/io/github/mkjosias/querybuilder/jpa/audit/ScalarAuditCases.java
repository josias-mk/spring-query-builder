package io.github.mkjosias.querybuilder.jpa.audit;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Currency;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.function.Function;

public final class ScalarAuditCases {

    public record Case(String attribute, List<Object> values, Function<Object, String> url, Function<Object, Comparable<?>> key,
            boolean settable) {

        public Comparable<?> keyOf(int id) {
            Object value = id <= 3 ? values.get(id - 1) : null;
            return value == null ? null : key.apply(value);
        }

        public String urlOf(int id) {
            return url.apply(values.get(id - 1));
        }
    }

    private ScalarAuditCases() {}

    private static Case of(String attribute, Function<Object, Comparable<?>> key, Object... values) {
        return new Case(attribute, List.of(values), String::valueOf, key, true);
    }

    private static Case of(String attribute, Function<Object, String> url, Function<Object, Comparable<?>> key, Object... values) {
        return new Case(attribute, List.of(values), url, key, true);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Function<Object, Comparable<?>> self() {
        return value -> (Comparable) value;
    }

    private static InetAddress address(String text) {
        try {
            return InetAddress.getByName(text);
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Calendar calendar(int day) {
        GregorianCalendar calendar = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        calendar.clear();
        calendar.set(2026, Calendar.JANUARY, day, 10, 0, 0);
        return calendar;
    }

    public static final List<Case> CASES = List.of(
            of("flag", self(), false, true, true),
            of("byteValue", self(), (byte) 1, (byte) 2, (byte) 3),
            of("shortValue", self(), (short) 1, (short) 2, (short) 3),
            of("intValue", self(), 1, 2, 3),
            of("longValue", self(), 1L, 2L, 3L),
            of("bigInteger", self(), BigInteger.ONE, BigInteger.TWO, BigInteger.valueOf(3)),
            of("doubleValue", self(), 1.5, 2.5, 3.5),
            of("floatValue", self(), 1.5f, 2.5f, 3.5f),
            of("decimalValue", self(), new BigDecimal("1.5"), new BigDecimal("2.5"), new BigDecimal("3.5")),
            of("letter", self(), 'a', 'b', 'c'),
            of("text", self(), "alpha", "beta", "gamma"),
            of("longText", self(), "alpha", "beta", "gamma"),
            of("chars", value -> String.valueOf((char[]) value), value -> String.valueOf((char[]) value),
                    "aa".toCharArray(), "bb".toCharArray(), "cc".toCharArray()),
            of("bytes", value -> Arrays.toString((byte[]) value), value -> Arrays.toString((byte[]) value),
                    new byte[] {1}, new byte[] {2}, new byte[] {3}),
            of("duration", self(), Duration.ofHours(1), Duration.ofHours(2), Duration.ofHours(3)),
            of("instant", self(), Instant.parse("2026-01-01T10:00:00Z"), Instant.parse("2026-01-02T10:00:00Z"),
                    Instant.parse("2026-01-03T10:00:00Z")),
            of("localDate", self(), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3)),
            of("dateTime", self(), LocalDateTime.of(2026, 1, 1, 10, 0), LocalDateTime.of(2026, 1, 2, 10, 0),
                    LocalDateTime.of(2026, 1, 3, 10, 0)),
            of("localTime", self(), LocalTime.of(10, 0), LocalTime.of(11, 0), LocalTime.of(12, 0)),
            of("offsetDateTime", value -> ((OffsetDateTime) value).toInstant(),
                    OffsetDateTime.parse("2026-01-01T10:00+01:00"), OffsetDateTime.parse("2026-01-02T10:00+01:00"),
                    OffsetDateTime.parse("2026-01-03T10:00+01:00")),
            of("offsetTime", value -> ((OffsetTime) value).toLocalTime(), OffsetTime.parse("10:00+01:00"),
                    OffsetTime.parse("11:00+01:00"), OffsetTime.parse("12:00+01:00")),
            of("zonedDateTime", value -> ((ZonedDateTime) value).toInstant(),
                    ZonedDateTime.of(2026, 1, 1, 10, 0, 0, 0, ZoneId.of("Europe/Paris")),
                    ZonedDateTime.of(2026, 1, 2, 10, 0, 0, 0, ZoneId.of("Europe/Paris")),
                    ZonedDateTime.of(2026, 1, 3, 10, 0, 0, 0, ZoneId.of("Europe/Paris"))),
            of("zoneOffset", value -> ((ZoneOffset) value).toString(), ZoneOffset.ofHours(1), ZoneOffset.ofHours(2),
                    ZoneOffset.ofHours(3)),
            of("timeZone", value -> ((TimeZone) value).getID(), value -> ((TimeZone) value).getID(),
                    TimeZone.getTimeZone("Africa/Abidjan"), TimeZone.getTimeZone("America/Chicago"),
                    TimeZone.getTimeZone("Europe/Paris")),
            of("calendar", value -> ((Calendar) value).getTimeInMillis(), calendar(1), calendar(2), calendar(3)),
            of("utilDate", value -> ((java.util.Date) value).getTime(),
                    java.util.Date.from(Instant.parse("2026-01-01T10:00:00Z")),
                    java.util.Date.from(Instant.parse("2026-01-02T10:00:00Z")),
                    java.util.Date.from(Instant.parse("2026-01-03T10:00:00Z"))),
            of("sqlDate", value -> ((java.sql.Date) value).toLocalDate(), java.sql.Date.valueOf("2026-01-01"),
                    java.sql.Date.valueOf("2026-01-02"), java.sql.Date.valueOf("2026-01-03")),
            of("sqlTime", value -> ((java.sql.Time) value).toLocalTime(), java.sql.Time.valueOf("10:00:00"),
                    java.sql.Time.valueOf("11:00:00"), java.sql.Time.valueOf("12:00:00")),
            of("sqlTimestamp", value -> ((java.sql.Timestamp) value).toLocalDateTime().toString(),
                    value -> ((java.sql.Timestamp) value).toLocalDateTime(),
                    java.sql.Timestamp.valueOf("2026-01-01 10:00:00"), java.sql.Timestamp.valueOf("2026-01-02 10:00:00"),
                    java.sql.Timestamp.valueOf("2026-01-03 10:00:00")),
            of("javaClass", value -> ((Class<?>) value).getName(), value -> ((Class<?>) value).getName(),
                    Integer.class, Long.class, String.class),
            of("currency", value -> ((Currency) value).getCurrencyCode(), Currency.getInstance("EUR"),
                    Currency.getInstance("GBP"), Currency.getInstance("USD")),
            of("locale", value -> ((Locale) value).toLanguageTag(), Locale.GERMAN, Locale.ENGLISH, Locale.FRENCH),
            of("uuid", self(), UUID.fromString("00000000-0000-0000-0000-000000000001"),
                    UUID.fromString("00000000-0000-0000-0000-000000000002"),
                    UUID.fromString("00000000-0000-0000-0000-000000000003")),
            of("address", value -> ((InetAddress) value).getHostAddress(), value -> ((InetAddress) value).getHostAddress(),
                    address("10.0.0.1"), address("10.0.0.2"), address("10.0.0.3")),
            of("level", self(), AuditScalar.Level.ALPHA, AuditScalar.Level.BETA, AuditScalar.Level.GAMMA),
            of("levelOrdinal", self(), AuditScalar.Level.ALPHA, AuditScalar.Level.BETA, AuditScalar.Level.GAMMA),
            new Case("tenTimes", List.of(10, 20, 30), String::valueOf, self(), false),
            of("price", value -> ((Money) value).cents(), new Money(100), new Money(200), new Money(300)),
            of("active", self(), false, true, true));

    public static List<AuditScalar> rows() {
        List<AuditScalar> rows = new ArrayList<>();
        for (int id = 1; id <= 4; id++) {
            rows.add(new AuditScalar(id));
        }
        for (Case current : CASES) {
            if (!current.settable()) {
                continue;
            }
            for (int id = 1; id <= 3; id++) {
                set(rows.get(id - 1), current.attribute(), current.values().get(id - 1));
            }
        }
        return rows;
    }

    public static Object get(Object entity, String attribute) {
        try {
            Field field = AuditScalar.class.getDeclaredField(attribute);
            field.setAccessible(true);
            return field.get(entity);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Object entity, String attribute, Object value) {
        try {
            Field field = AuditScalar.class.getDeclaredField(attribute);
            field.setAccessible(true);
            field.set(entity, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
