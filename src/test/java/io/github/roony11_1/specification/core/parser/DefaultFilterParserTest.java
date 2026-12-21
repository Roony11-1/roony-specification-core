package io.github.roony11_1.specification.core.parser;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.core.parser.syntax.IFilterSyntax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultFilterParserTest
{
    private IFilterSyntax customSyntax;

    private DefaultFilterParser parser;

    @BeforeEach
    void setUp()
    {
        customSyntax = mock(IFilterSyntax.class);
        parser = DefaultFilterParser.withDefaults();
    }

    // ---------------- valores vacios ----------------

    @Test
    void valorNuloNoGeneraCondicion()
    {
        assertThat(parser.parse("nombre", null)).isEmpty();
    }

    @Test
    void valorVacioNoGeneraCondicion()
    {
        assertThat(parser.parse("nombre", "")).isEmpty();
    }

    // ---------------- igualdad ----------------

    @Test
    void valorSimpleEsIgualdad()
    {
        assertThat(parser.parse("nombre", "Congelados"))
            .contains(new FilterCondition("nombre", FilterOperator.EQ, "Congelados"));
    }

    @Test
    void valorConEspaciosSeConservaEnIgualdad()
    {
        assertThat(parser.parse("nombre", " Juan "))
            .contains(new FilterCondition("nombre", FilterOperator.EQ, " Juan "));
    }

    @Test
    void valorEnBlancoLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("nombre", "   "), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    // ---------------- sintaxis con pipe ----------------

    @Test
    void operadorExplicito()
    {
        assertThat(parser.parse("precio", "gt|5"))
            .contains(new FilterCondition("precio", FilterOperator.GT, "5"));
    }

    @Test
    void operadorCaseInsensitive()
    {
        assertThat(parser.parse("nombre", "LIKE|Con"))
            .contains(new FilterCondition("nombre", FilterOperator.LIKE, "Con"));
    }

    @Test
    void operadorConAliasNeq()
    {
        assertThat(parser.parse("estado", "neq|INACTIVO"))
            .contains(new FilterCondition("estado", FilterOperator.NE, "INACTIVO"));
    }

    @Test
    void operadorInvalidoLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("nombre", "FOO|abc"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
        assertThat(ex.getField()).isEqualTo("nombre");
        assertThat(ex).hasMessageContaining("FOO");
    }

    @Test
    void operadorEscalarSinValorLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("precio", "gt|"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
        assertThat(ex).hasMessageContaining("requiere un valor");
    }

    @Test
    void operadorEscalarConDosValoresLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("precio", "gt|1|2"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
    }

    @Test
    void pipeSinOperadorLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("nombre", "|valor"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    // ---------------- unarios ----------------

    @Test
    void isNullNoConsumeValor()
    {
        assertThat(parser.parse("descripcion", "IS_NULL|"))
            .contains(new FilterCondition("descripcion", FilterOperator.IS_NULL, null));
    }

    @Test
    void isNotNullNoConsumeValor()
    {
        assertThat(parser.parse("descripcion", "is_not_null|"))
            .contains(new FilterCondition("descripcion", FilterOperator.IS_NOT_NULL, null));
    }

    @Test
    void unarioIgnoraElValorRecibido()
    {
        assertThat(parser.parse("descripcion", "IS_NULL|true"))
            .contains(new FilterCondition("descripcion", FilterOperator.IS_NULL, null));
    }

    // ---------------- IN ----------------

    @Test
    void sintaxisInConComas()
    {
        assertThat(parser.parse("id", "in:1,2,3"))
            .contains(new FilterCondition("id", FilterOperator.IN, "1,2,3"));
    }

    @Test
    void sintaxisInEsCaseInsensitive()
    {
        assertThat(parser.parse("id", "IN:1,2"))
            .contains(new FilterCondition("id", FilterOperator.IN, "1,2"));

        assertThat(parser.parse("id", "In:1,2"))
            .contains(new FilterCondition("id", FilterOperator.IN, "1,2"));
    }

    @Test
    void sintaxisInNormalizaEspacios()
    {
        assertThat(parser.parse("id", "in: 1 , 2 , 3 "))
            .contains(new FilterCondition("id", FilterOperator.IN, "1,2,3"));
    }

    @Test
    void sintaxisInVaciaLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("id", "in:"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
        assertThat(ex).hasMessageContaining("IN");
    }

    @Test
    void sintaxisInConElementoVacioLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("id", "in:1,,2"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    @Test
    void inConSintaxisPipe()
    {
        assertThat(parser.parse("id", "IN|1,2,3"))
            .contains(new FilterCondition("id", FilterOperator.IN, "1,2,3"));
    }

    // ---------------- BETWEEN ----------------

    @Test
    void sintaxisBetweenConDosValores()
    {
        assertThat(parser.parse("precio", "between|0|10"))
            .contains(new FilterCondition("precio", FilterOperator.BETWEEN, "0", "10"));
    }

    @Test
    void sintaxisBetweenEsCaseInsensitive()
    {
        assertThat(parser.parse("precio", "BETWEEN:0,10"))
            .contains(new FilterCondition("precio", FilterOperator.BETWEEN, "0", "10"));
    }

    @Test
    void sintaxisBetweenConPuntoYComaEnLosValores()
    {
        assertThat(parser.parse("precio", "between:0,10"))
            .contains(new FilterCondition("precio", FilterOperator.BETWEEN, "0", "10"));
    }

    @Test
    void sintaxisBetweenSinSegundoValorLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("precio", "between|0|"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void sintaxisBetweenConTresValoresLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("precio", "between|0|10|20"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
    }

    @Test
    void sintaxisBetweenMalformadaLanzaFilterException()
    {
        assertThat(catchThrowableOfType(
            () -> parser.parse("precio", "between:0"), FilterException.class))
            .hasMessageContaining("BETWEEN");

        assertThat(catchThrowableOfType(
            () -> parser.parse("precio", "between:0,"), FilterException.class))
            .hasMessageContaining("BETWEEN");

        assertThat(catchThrowableOfType(
            () -> parser.parse("precio", "between:0,10,20"), FilterException.class))
            .hasMessageContaining("BETWEEN");
    }

    // ---------------- escapes ----------------

    @Test
    void pipeEscapadoFormaParteDelValor()
    {
        assertThat(parser.parse("q", "a\\|b"))
            .contains(new FilterCondition("q", FilterOperator.EQ, "a|b"));
    }

    @Test
    void barraInvertidaEscapadaSeConserva()
    {
        assertThat(parser.parse("q", "a\\\\b"))
            .contains(new FilterCondition("q", FilterOperator.EQ, "a\\b"));
    }

    @Test
    void pipeEscapadoDentroDeUnOperadorExplicito()
    {
        assertThat(parser.parse("q", "eq|a\\|b"))
            .contains(new FilterCondition("q", FilterOperator.EQ, "a|b"));
    }

    // ---------------- campo ----------------

    @Test
    void campoNuloLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse(null, "valor"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void campoVacioLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("  ", "valor"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    // ---------------- extension ----------------

    @Test
    void usaLaPrimeraSintaxisQueSoportaElValor()
    {
        FilterCondition condition = new FilterCondition("campo", FilterOperator.EQ, "valor");
        when(customSyntax.supports("valor")).thenReturn(true);
        when(customSyntax.parse("campo", "valor")).thenReturn(condition);

        DefaultFilterParser custom = new DefaultFilterParser(
            List.of(customSyntax, new io.github.roony11_1.specification.core.parser.syntax.EqualitySyntax()));

        assertThat(custom.parse("campo", "valor")).contains(condition);
    }

    @Test
    void sinSintaxisQueSoporteElValorLanzaFilterException()
    {
        FilterCondition condition = new FilterCondition("campo", FilterOperator.EQ, "valor");
        when(customSyntax.supports("valor")).thenReturn(false);

        DefaultFilterParser custom = new DefaultFilterParser(List.of(customSyntax));

        FilterException ex = catchThrowableOfType(
            () -> custom.parse("campo", "valor"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
        assertThat(condition).isNotNull();
    }

    @Test
    void constructorSinSintaxisLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new DefaultFilterParser(List.of()), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void constructorConSintaxisNulaLanzaNullPointerException()
    {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> new DefaultFilterParser(null))
            .isInstanceOf(NullPointerException.class);
    }
}
