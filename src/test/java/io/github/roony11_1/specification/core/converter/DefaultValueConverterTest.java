package io.github.roony11_1.specification.core.converter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.converter.parser.IValueParser;
import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DefaultValueConverterTest
{
    private IValueParser customParser;

    private DefaultValueConverter converter;

    @BeforeEach
    void setUp()
    {
        customParser = mock(IValueParser.class);
        converter = new DefaultValueConverter();
    }

    // ---------------- valores vacios ----------------

    @Test
    void valorNuloDevuelveNull()
    {
        assertThat(converter.convert(Integer.class, null)).isNull();
    }

    @Test
    void valorVacioDevuelveNull()
    {
        assertThat(converter.convert(Integer.class, "")).isNull();
        assertThat(converter.convert(Integer.class, "   ")).isNull();
    }

    @Test
    void tipoDestinoNuloDevuelveElValorCrudo()
    {
        assertThat(converter.convert(null, "abc")).isEqualTo("abc");
    }

    @Test
    void tipoObjectDevuelveElValorCrudo()
    {
        assertThat(converter.convert(Object.class, "abc")).isEqualTo("abc");
    }

    @Test
    void tipoStringDevuelveElValorSinRecortar()
    {
        assertThat(converter.convert(String.class, "  abc  ")).isEqualTo("  abc  ");
    }

    // ---------------- tipos soportados ----------------

    @Test
    void convierteEnterosYDecimales()
    {
        assertThat(converter.convert(Integer.class, "42")).isEqualTo(42);
        assertThat(converter.convert(int.class, "42")).isEqualTo(42);
        assertThat(converter.convert(Long.class, "42")).isEqualTo(42L);
        assertThat(converter.convert(Double.class, "3.5")).isEqualTo(3.5);
        assertThat(converter.convert(Float.class, "3.5")).isEqualTo(3.5f);
        assertThat(converter.convert(Short.class, "3")).isEqualTo((short) 3);
        assertThat(converter.convert(Byte.class, "3")).isEqualTo((byte) 3);
    }

    @Test
    void convierteBigDecimal()
    {
        assertThat(converter.convert(BigDecimal.class, "10.50"))
            .isEqualTo(new BigDecimal("10.50"));
    }

    @Test
    void recortaEspaciosEnTiposNoString()
    {
        assertThat(converter.convert(Integer.class, " 42 ")).isEqualTo(42);
    }

    @Test
    void convierteBooleanos()
    {
        assertThat(converter.convert(Boolean.class, "true")).isEqualTo(true);
        assertThat(converter.convert(Boolean.class, "FALSE")).isEqualTo(false);
        assertThat(converter.convert(boolean.class, "True")).isEqualTo(true);
    }

    @Test
    void convierteEnums()
    {
        assertThat(converter.convert(Estado.class, "ACTIVO")).isEqualTo(Estado.ACTIVO);
    }

    @Test
    void convierteEnumsSinDistinguirMayusculas()
    {
        assertThat(converter.convert(Estado.class, "activo")).isEqualTo(Estado.ACTIVO);
    }

    @Test
    void convierteFechas()
    {
        assertThat(converter.convert(LocalDate.class, "2026-08-01"))
            .isEqualTo(LocalDate.of(2026, 8, 1));

        assertThat(converter.convert(LocalDateTime.class, "2026-08-01T10:30:00"))
            .isEqualTo(LocalDateTime.of(2026, 8, 1, 10, 30, 0));

        assertThat(converter.convert(Instant.class, "2026-08-01T10:30:00Z"))
            .isEqualTo(Instant.parse("2026-08-01T10:30:00Z"));

        assertThat(converter.convert(OffsetDateTime.class, "2026-08-01T10:30:00+02:00"))
            .isEqualTo(OffsetDateTime.parse("2026-08-01T10:30:00+02:00"));
    }

    @Test
    void convierteUuid()
    {
        String raw = "123e4567-e89b-12d3-a456-426614174000";

        assertThat(converter.convert(UUID.class, raw)).isEqualTo(UUID.fromString(raw));
    }

    // ---------------- errores ----------------

    @Test
    void numeroInvalidoLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> converter.convert(Integer.class, "abc"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
        assertThat(ex.getCause()).isInstanceOf(NumberFormatException.class);
    }

    @Test
    void booleanInvalidoLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convert(Boolean.class, "yes"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
    }

    @Test
    void enumInvalidoLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convert(Estado.class, "OTRO"), FilterException.class)
            .getMessage()).contains("Estado");
    }

    @Test
    void fechaInvalidaLanzaFilterExceptionConFormatoEsperado()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convert(LocalDate.class, "01-08-2026"), FilterException.class)
            .getDetail()).contains("yyyy-MM-dd");

        assertThat(catchThrowableOfType(
            () -> converter.convert(Instant.class, "ayer"), FilterException.class)
            .getDetail()).contains("ISO-8601");
    }

    @Test
    void uuidInvalidoLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convert(UUID.class, "no-es-uuid"), FilterException.class)
            .getMessage()).contains("UUID");
    }

    @Test
    void tipoDesconocidoLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> converter.convert(StringBuilder.class, "abc"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.UNSUPPORTED_TYPE);
        assertThat(ex.getMessage()).contains("StringBuilder");
    }

    // ---------------- listas ----------------

    @Test
    void convierteListaCompleta()
    {
        assertThat(converter.convertList(Long.class, "1,2,3"))
            .containsExactly(1L, 2L, 3L);
    }

    @Test
    void convierteListaTolerandoEspacios()
    {
        assertThat(converter.convertList(String.class, "a, b ,c"))
            .containsExactly("a", "b", "c");
    }

    @Test
    void listaVaciaLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convertList(Long.class, ""), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void listaNulaLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convertList(Long.class, null), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void listaConElementoVacioLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convertList(Long.class, "1,,3"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    @Test
    void listaConComaFinalLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> converter.convertList(Long.class, "1,2,"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    // ---------------- extension ----------------

    @Test
    void delegaEnElParserQueSoportaElTipo()
    {
        when(customParser.supports(Integer.class)).thenReturn(true);
        when(customParser.parse(Integer.class, "42")).thenReturn(42);

        DefaultValueConverter custom = new DefaultValueConverter(List.of(customParser));

        assertThat(custom.convert(Integer.class, "42")).isEqualTo(42);
        verify(customParser).parse(Integer.class, "42");
    }

    @Test
    void omiteLosParsersQueNoSoportanElTipo()
    {
        when(customParser.supports(Integer.class)).thenReturn(false);

        DefaultValueConverter custom = new DefaultValueConverter(List.of(customParser));

        assertThat(catchThrowableOfType(
            () -> custom.convert(Integer.class, "42"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.UNSUPPORTED_TYPE);

        verify(customParser, never()).parse(Integer.class, "42");
    }

    @Test
    void constructorSinParsersLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> new DefaultValueConverter(List.of()), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.UNSUPPORTED_TYPE);
    }

    @Test
    void constructorConParsersNulosLanzaNullPointerException()
    {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new DefaultValueConverter(null))
            .isInstanceOf(NullPointerException.class);
    }

    enum Estado { ACTIVO, INACTIVO }
}
