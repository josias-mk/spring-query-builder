package io.github.mkjosias.querybuilder.conversion;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

public final class DefaultConversion implements Conversion {

    private static final Map<Class<?>, Function<String, Object>> CONVERTERS = Map.ofEntries(
            Map.entry(String.class, raw -> raw),
            Map.entry(Long.class, Long::valueOf),
            Map.entry(long.class, Long::valueOf),
            Map.entry(Integer.class, Integer::valueOf),
            Map.entry(int.class, Integer::valueOf),
            Map.entry(Short.class, Short::valueOf),
            Map.entry(short.class, Short::valueOf),
            Map.entry(Byte.class, Byte::valueOf),
            Map.entry(byte.class, Byte::valueOf),
            Map.entry(Double.class, DefaultConversion::finiteDouble),
            Map.entry(double.class, DefaultConversion::finiteDouble),
            Map.entry(Float.class, DefaultConversion::finiteFloat),
            Map.entry(float.class, DefaultConversion::finiteFloat),
            Map.entry(BigDecimal.class, BigDecimal::new),
            Map.entry(BigInteger.class, BigInteger::new),
            Map.entry(Boolean.class, DefaultConversion::bool),
            Map.entry(boolean.class, DefaultConversion::bool),
            Map.entry(Character.class, DefaultConversion::character),
            Map.entry(char.class, DefaultConversion::character),
            Map.entry(UUID.class, UUID::fromString),
            Map.entry(LocalDate.class, LocalDate::parse),
            Map.entry(LocalTime.class, LocalTime::parse),
            Map.entry(LocalDateTime.class, LocalDateTime::parse),
            Map.entry(OffsetDateTime.class, OffsetDateTime::parse),
            Map.entry(ZonedDateTime.class, ZonedDateTime::parse),
            Map.entry(Instant.class, Instant::parse),
            Map.entry(java.sql.Date.class, raw -> java.sql.Date.valueOf(LocalDate.parse(raw))),
            Map.entry(java.sql.Time.class, raw -> java.sql.Time.valueOf(LocalTime.parse(raw))),
            Map.entry(java.sql.Timestamp.class, raw -> java.sql.Timestamp.valueOf(LocalDateTime.parse(raw))));

    @Override
    public boolean supports(Class<?> type) {
        return type.isEnum() || CONVERTERS.containsKey(type);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <V> V convert(String raw, Class<V> type) {
        try {
            if (type.isEnum()) {
                return (V) Enum.valueOf((Class) type, raw);
            }
            Function<String, Object> converter = CONVERTERS.get(type);
            if (converter == null) {
                throw new IllegalStateException("no conversion for type " + type.getName() + ": give the declaration a Conversion that supports it");
            }
            return (V) converter.apply(raw);
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new IllegalArgumentException("unreadable value: " + raw, e);
        }
    }

    private static Double finiteDouble(String raw) {
        double value = Double.parseDouble(raw);
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("unreadable value: " + raw);
        }
        return value;
    }

    private static Float finiteFloat(String raw) {
        float value = Float.parseFloat(raw);
        if (!Float.isFinite(value)) {
            throw new IllegalArgumentException("unreadable value: " + raw);
        }
        return value;
    }

    private static Boolean bool(String raw) {
        switch (raw.toLowerCase(java.util.Locale.ROOT)) {
            case "true", "1", "yes", "on" -> {
                return Boolean.TRUE;
            }
            case "false", "0", "no", "off" -> {
                return Boolean.FALSE;
            }
            default -> {}
        }
        throw new IllegalArgumentException("unreadable value: " + raw);
    }

    private static Character character(String raw) {
        if (raw.length() != 1) {
            throw new IllegalArgumentException("unreadable value: " + raw);
        }
        return raw.charAt(0);
    }
}
