package io.github.mkjosias.querybuilder.conversion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConversionTests {

    private enum Level { LOW, HIGH }

    private final Conversion conversion = new DefaultConversion();

    @Test
    void numbersAreConvertedToTheirType() {
        assertThat(conversion.convert("12", Integer.class)).isEqualTo(12);
        assertThat(conversion.convert("12", int.class)).isEqualTo(12);
        assertThat(conversion.convert("12", Long.class)).isEqualTo(12L);
        assertThat(conversion.convert("12", Short.class)).isEqualTo((short) 12);
        assertThat(conversion.convert("12", Byte.class)).isEqualTo((byte) 12);
        assertThat(conversion.convert("12.5", Double.class)).isEqualTo(12.5);
        assertThat(conversion.convert("12.5", Float.class)).isEqualTo(12.5f);
        assertThat(conversion.convert("12.50", BigDecimal.class)).isEqualTo(new BigDecimal("12.50"));
        assertThat(conversion.convert("123456789012345678901234567890", BigInteger.class))
                .isEqualTo(new BigInteger("123456789012345678901234567890"));
    }

    @Test
    void textBooleansAndCharactersAreConverted() {
        assertThat(conversion.convert("a b", String.class)).isEqualTo("a b");
        assertThat(conversion.convert("true", Boolean.class)).isTrue();
        assertThat(conversion.convert("false", boolean.class)).isFalse();
        assertThat(conversion.convert("x", Character.class)).isEqualTo('x');
    }

    @Test
    void aBooleanAcceptsTheWordsOfAFormWhateverTheCase() {
        for (String yes : new String[] {"true", "1", "yes", "on", "TRUE", "On"}) {
            assertThat(conversion.convert(yes, Boolean.class)).as(yes).isTrue();
        }
        for (String no : new String[] {"false", "0", "no", "off", "FALSE", "Off"}) {
            assertThat(conversion.convert(no, Boolean.class)).as(no).isFalse();
        }
    }

    @Test
    void datesAndTimesAreConvertedFromIso8601() {
        assertThat(conversion.convert("2026-07-01", LocalDate.class)).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(conversion.convert("10:15:30", LocalTime.class)).isEqualTo(LocalTime.of(10, 15, 30));
        assertThat(conversion.convert("2026-07-01T10:15:30", LocalDateTime.class)).isEqualTo(LocalDateTime.of(2026, 7, 1, 10, 15, 30));
        assertThat(conversion.convert("2026-07-01T10:15:30+02:00", OffsetDateTime.class))
                .isEqualTo(OffsetDateTime.parse("2026-07-01T10:15:30+02:00"));
        assertThat(conversion.convert("2026-07-01T10:15:30+02:00[Europe/Paris]", ZonedDateTime.class))
                .isEqualTo(ZonedDateTime.parse("2026-07-01T10:15:30+02:00[Europe/Paris]"));
        assertThat(conversion.convert("2026-07-01T10:15:30Z", Instant.class)).isEqualTo(Instant.parse("2026-07-01T10:15:30Z"));
    }

    @Test
    void identifiersAndEnumsAreConverted() {
        UUID id = UUID.randomUUID();

        assertThat(conversion.convert(id.toString(), UUID.class)).isEqualTo(id);
        assertThat(conversion.convert("HIGH", Level.class)).isEqualTo(Level.HIGH);
    }

    @Test
    void anUnreadableValueIsAnIllegalArgumentThatNamesOnlyTheValue() {
        assertThatThrownBy(() -> conversion.convert("many", Integer.class)).isInstanceOf(IllegalArgumentException.class).hasMessage("unreadable value: many");
        assertThatThrownBy(() -> conversion.convert("300", Byte.class)).isInstanceOf(IllegalArgumentException.class).hasMessage("unreadable value: 300");
        assertThatThrownBy(() -> conversion.convert("maybe", Boolean.class)).isInstanceOf(IllegalArgumentException.class).hasMessage("unreadable value: maybe");
        assertThatThrownBy(() -> conversion.convert("ab", Character.class)).isInstanceOf(IllegalArgumentException.class).hasMessage("unreadable value: ab");
        assertThatThrownBy(() -> conversion.convert("not-a-uuid", UUID.class)).isInstanceOf(IllegalArgumentException.class).hasMessage("unreadable value: not-a-uuid");
        assertThatThrownBy(() -> conversion.convert("2026-13-45", LocalDate.class)).isInstanceOf(IllegalArgumentException.class).hasMessage("unreadable value: 2026-13-45");
        assertThatThrownBy(() -> conversion.convert("MEDIUM", Level.class)).isInstanceOf(IllegalArgumentException.class).hasMessage("unreadable value: MEDIUM");
    }

    @Test
    void aTypeWithoutConversionIsAnErrorOfTheDeclarationNotOfTheClient() {
        assertThatThrownBy(() -> conversion.convert("x", Object.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no conversion for type");
    }
}
