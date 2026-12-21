package io.github.roony11_1.specification.core.converter.parser;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class ValueParsersTest
{
    enum Estado { ACTIVO, INACTIVO }

    // ---------------- NumberValueParser ----------------

    @Test
    void numberSoportaPrimitivosWrappersYBigNumbers()
    {
        NumberValueParser parser = new NumberValueParser();

        assertThat(parser.supports(Integer.class)).isTrue();
        assertThat(parser.supports(int.class)).isTrue();
        assertThat(parser.supports(Long.class)).isTrue();
        assertThat(parser.supports(long.class)).isTrue();
        assertThat(parser.supports(Short.class)).isTrue();
        assertThat(parser.supports(Byte.class)).isTrue();
        assertThat(parser.supports(Double.class)).isTrue();
        assertThat(parser.supports(double.class)).isTrue();
        assertThat(parser.supports(Float.class)).isTrue();
        assertThat(parser.supports(BigDecimal.class)).isTrue();
        assertThat(parser.supports(BigInteger.class)).isTrue();
        assertThat(parser.supports(String.class)).isFalse();
        assertThat(parser.supports(null)).isFalse();
    }

    @Test
    void numberConvierteCadaTipo()
    {
        NumberValueParser parser = new NumberValueParser();

        assertThat(parser.parse(Integer.class, "1")).isEqualTo(1);
        assertThat(parser.parse(Long.class, "1")).isEqualTo(1L);
        assertThat(parser.parse(Short.class, "1")).isEqualTo((short) 1);
        assertThat(parser.parse(Byte.class, "1")).isEqualTo((byte) 1);
        assertThat(parser.parse(Double.class, "1.5")).isEqualTo(1.5);
        assertThat(parser.parse(Float.class, "1.5")).isEqualTo(1.5f);
        assertThat(parser.parse(BigDecimal.class, "1.5")).isEqualTo(new BigDecimal("1.5"));
        assertThat(parser.parse(BigInteger.class, "15")).isEqualTo(new BigInteger("15"));
    }

    @Test
    void numberInvalidoLanzaFilterException()
    {
        NumberValueParser parser = new NumberValueParser();

        assertThat(catchThrowableOfType(
            () -> parser.parse(Integer.class, "abc"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
    }

    @Test
    void numberFueraDeRangoLanzaFilterException()
    {
        NumberValueParser parser = new NumberValueParser();

        assertThat(catchThrowableOfType(
            () -> parser.parse(Integer.class, "999999999999"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
    }

    // ---------------- BooleanValueParser ----------------

    @Test
    void booleanSoloSoportaBoolean()
    {
        BooleanValueParser parser = new BooleanValueParser();

        assertThat(parser.supports(Boolean.class)).isTrue();
        assertThat(parser.supports(boolean.class)).isTrue();
        assertThat(parser.supports(String.class)).isFalse();
    }

    @Test
    void booleanEsEstricto()
    {
        BooleanValueParser parser = new BooleanValueParser();

        assertThat(parser.parse(Boolean.class, "true")).isEqualTo(true);
        assertThat(parser.parse(Boolean.class, "FALSE")).isEqualTo(false);
        assertThat(catchThrowableOfType(
            () -> parser.parse(Boolean.class, "yes"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
        assertThat(catchThrowableOfType(
            () -> parser.parse(Boolean.class, "1"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
    }

    // ---------------- EnumValueParser ----------------

    @Test
    void enumSoloSoportaEnums()
    {
        EnumValueParser parser = new EnumValueParser();

        assertThat(parser.supports(Estado.class)).isTrue();
        assertThat(parser.supports(String.class)).isFalse();
        assertThat(parser.supports(null)).isFalse();
    }

    @Test
    void enumBuscaPorNombreExactoYCaseInsensitive()
    {
        EnumValueParser parser = new EnumValueParser();

        assertThat(parser.parse(Estado.class, "ACTIVO")).isEqualTo(Estado.ACTIVO);
        assertThat(parser.parse(Estado.class, "activo")).isEqualTo(Estado.ACTIVO);
        assertThat(parser.parse(Estado.class, " inactivo ")).isEqualTo(Estado.INACTIVO);
    }

    @Test
    void enumInvalidoLanzaFilterException()
    {
        EnumValueParser parser = new EnumValueParser();

        FilterException ex = catchThrowableOfType(
            () -> parser.parse(Estado.class, "OTRO"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
        assertThat(ex.getMessage()).contains("Estado");
        assertThat(ex.getMessage()).contains("OTRO");
    }

    // ---------------- TemporalValueParser ----------------

    @Test
    void temporalSoportaTiposIso()
    {
        TemporalValueParser parser = new TemporalValueParser();

        assertThat(parser.supports(LocalDate.class)).isTrue();
        assertThat(parser.supports(LocalDateTime.class)).isTrue();
        assertThat(parser.supports(LocalTime.class)).isTrue();
        assertThat(parser.supports(Instant.class)).isTrue();
        assertThat(parser.supports(OffsetDateTime.class)).isTrue();
        assertThat(parser.supports(String.class)).isFalse();
    }

    @Test
    void temporalConvierteCadaTipo()
    {
        TemporalValueParser parser = new TemporalValueParser();

        assertThat(parser.parse(LocalDate.class, "2026-08-01"))
            .isEqualTo(LocalDate.parse("2026-08-01"));
        assertThat(parser.parse(LocalDateTime.class, "2026-08-01T10:30:00"))
            .isEqualTo(LocalDateTime.parse("2026-08-01T10:30:00"));
        assertThat(parser.parse(LocalTime.class, "10:30:00"))
            .isEqualTo(LocalTime.parse("10:30:00"));
        assertThat(parser.parse(Instant.class, "2026-08-01T10:30:00Z"))
            .isEqualTo(Instant.parse("2026-08-01T10:30:00Z"));
        assertThat(parser.parse(OffsetDateTime.class, "2026-08-01T10:30:00+02:00"))
            .isEqualTo(OffsetDateTime.parse("2026-08-01T10:30:00+02:00"));
    }

    @Test
    void temporalInvalidoLanzaFilterExceptionConPistaDeFormato()
    {
        TemporalValueParser parser = new TemporalValueParser();

        assertThat(catchThrowableOfType(
            () -> parser.parse(LocalDate.class, "01-08-2026"), FilterException.class)
            .getDetail()).contains("yyyy-MM-dd");

        assertThat(catchThrowableOfType(
            () -> parser.parse(LocalDateTime.class, "ayer"), FilterException.class)
            .getDetail()).contains("yyyy-MM-ddTHH:mm:ss");

        assertThat(catchThrowableOfType(
            () -> parser.parse(LocalTime.class, "ayer"), FilterException.class)
            .getDetail()).contains("HH:mm:ss");

        assertThat(catchThrowableOfType(
            () -> parser.parse(OffsetDateTime.class, "ayer"), FilterException.class)
            .getDetail()).contains("ISO-8601");
    }

    // ---------------- UuidValueParser ----------------

    @Test
    void uuidSoloSoportaUuid()
    {
        UuidValueParser parser = new UuidValueParser();

        assertThat(parser.supports(UUID.class)).isTrue();
        assertThat(parser.supports(String.class)).isFalse();
    }

    @Test
    void uuidConvierteValorValido()
    {
        UuidValueParser parser = new UuidValueParser();
        String raw = "123e4567-e89b-12d3-a456-426614174000";

        assertThat(parser.parse(UUID.class, raw)).isEqualTo(UUID.fromString(raw));
    }

    @Test
    void uuidInvalidoLanzaFilterException()
    {
        UuidValueParser parser = new UuidValueParser();

        assertThat(catchThrowableOfType(
            () -> parser.parse(UUID.class, "no-es-uuid"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
    }

    // ---------------- CharacterValueParser ----------------

    @Test
    void characterSoloSoportaCharacterYChar()
    {
        CharacterValueParser parser = new CharacterValueParser();

        assertThat(parser.supports(Character.class)).isTrue();
        assertThat(parser.supports(char.class)).isTrue();
        assertThat(parser.supports(String.class)).isFalse();
    }

    @Test
    void characterConvierteUnSoloCaracter()
    {
        CharacterValueParser parser = new CharacterValueParser();

        assertThat(parser.parse(Character.class, "a")).isEqualTo('a');
        assertThat(parser.parse(char.class, " Z ")).isEqualTo('Z');
    }

    @Test
    void characterInvalidoLanzaFilterException()
    {
        CharacterValueParser parser = new CharacterValueParser();

        assertThat(catchThrowableOfType(
            () -> parser.parse(Character.class, "ab"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
        assertThat(catchThrowableOfType(
            () -> parser.parse(Character.class, "  "), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
    }
}
