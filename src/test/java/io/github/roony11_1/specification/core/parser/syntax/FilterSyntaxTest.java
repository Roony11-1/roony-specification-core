package io.github.roony11_1.specification.core.parser.syntax;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class FilterSyntaxTest
{
    // ---------------- EqualitySyntax ----------------

    @Test
    void equalityAceptaCualquierValor()
    {
        EqualitySyntax syntax = new EqualitySyntax();

        assertThat(syntax.supports("cualquiera")).isTrue();
        assertThat(syntax.parse("campo", "valor"))
            .isEqualTo(new FilterCondition("campo", FilterOperator.EQ, "valor"));
    }

    @Test
    void equalityDesescapaElPipe()
    {
        EqualitySyntax syntax = new EqualitySyntax();
        FilterCondition condition = syntax.parse("campo", "a\\|b");

        assertThat(condition.getValue()).isEqualTo("a|b");
    }

    // ---------------- PipeSyntax ----------------

    @Test
    void pipeDetectaElSeparador()
    {
        PipeSyntax syntax = new PipeSyntax();

        assertThat(syntax.supports("gt|5")).isTrue();
        assertThat(syntax.supports("sin-pipe")).isFalse();
        assertThat(syntax.supports("a\\|b")).isFalse();
        assertThat(syntax.supports(null)).isFalse();
    }

    @Test
    void pipeConOperadorEscalar()
    {
        PipeSyntax syntax = new PipeSyntax();
        FilterCondition condition = syntax.parse("precio", "gte|10");

        assertThat(condition.getField()).isEqualTo("precio");
        assertThat(condition.getOperator()).isEqualTo(FilterOperator.GTE);
        assertThat(condition.getValue()).isEqualTo("10");
    }

    @Test
    void pipeConOperadorUnario()
    {
        PipeSyntax syntax = new PipeSyntax();

        assertThat(syntax.parse("campo", "is_null|").getOperator())
            .isEqualTo(FilterOperator.IS_NULL);
    }

    @Test
    void pipeConOperadorBinario()
    {
        PipeSyntax syntax = new PipeSyntax();
        FilterCondition condition = syntax.parse("precio", "between|1|9");

        assertThat(condition.getOperator()).isEqualTo(FilterOperator.BETWEEN);
        assertThat(condition.getValue()).isEqualTo("1");
        assertThat(condition.getValue2()).isEqualTo("9");
    }

    @Test
    void pipeConOperadorDesconocidoLanzaFilterException()
    {
        PipeSyntax syntax = new PipeSyntax();

        FilterException ex = catchThrowableOfType(
            () -> syntax.parse("campo", "foo|1"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void pipeBinarioConUnSoloValorLanzaFilterException()
    {
        PipeSyntax syntax = new PipeSyntax();

        FilterException ex = catchThrowableOfType(
            () -> syntax.parse("campo", "between|1"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void pipeEscalarSinValorLanzaFilterException()
    {
        PipeSyntax syntax = new PipeSyntax();

        FilterException ex = catchThrowableOfType(
            () -> syntax.parse("campo", "eq|"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void pipeEscalarConDosValoresLanzaFilterException()
    {
        PipeSyntax syntax = new PipeSyntax();

        FilterException ex = catchThrowableOfType(
            () -> syntax.parse("campo", "eq|1|2"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
    }

    // ---------------- InSyntax ----------------

    @Test
    void inDetectaElPrefijo()
    {
        InSyntax syntax = new InSyntax();

        assertThat(syntax.supports("in:1,2")).isTrue();
        assertThat(syntax.supports("IN:1,2")).isTrue();
        assertThat(syntax.supports("In:1,2")).isTrue();
        assertThat(syntax.supports("eq:1")).isFalse();
        assertThat(syntax.supports(null)).isFalse();
    }

    @Test
    void inNormalizaLosValores()
    {
        InSyntax syntax = new InSyntax();

        assertThat(syntax.parse("id", "in: 1 , 2 "))
            .isEqualTo(new FilterCondition("id", FilterOperator.IN, "1,2"));
    }

    @Test
    void inVacioLanzaFilterException()
    {
        InSyntax syntax = new InSyntax();

        FilterException ex = catchThrowableOfType(
            () -> syntax.parse("id", "in:"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void inConElementoVacioLanzaFilterException()
    {
        InSyntax syntax = new InSyntax();

        FilterException ex = catchThrowableOfType(
            () -> syntax.parse("id", "in:1,,3"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    // ---------------- BetweenSyntax ----------------

    @Test
    void betweenDetectaElPrefijo()
    {
        BetweenSyntax syntax = new BetweenSyntax();

        assertThat(syntax.supports("between:1,2")).isTrue();
        assertThat(syntax.supports("BETWEEN:1,2")).isTrue();
        assertThat(syntax.supports("in:1,2")).isFalse();
        assertThat(syntax.supports(null)).isFalse();
    }

    @Test
    void betweenConDosValores()
    {
        BetweenSyntax syntax = new BetweenSyntax();

        assertThat(syntax.parse("precio", "between:1,9"))
            .isEqualTo(new FilterCondition("precio", FilterOperator.BETWEEN, "1", "9"));
    }

    @Test
    void betweenConCantidadIncorrectaLanzaFilterException()
    {
        BetweenSyntax syntax = new BetweenSyntax();

        assertThat(catchThrowableOfType(
            () -> syntax.parse("precio", "between:1"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);

        assertThat(catchThrowableOfType(
            () -> syntax.parse("precio", "between:1,2,3"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
    }
}
