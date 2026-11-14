package io.github.roony11_1.specification.core.filter;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class FilterConditionTest
{
    // ---------------- validacion ----------------

    @Test
    void campoNuloLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition(null, FilterOperator.EQ, "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(ex.getField()).isNull();
    }

    @Test
    void campoVacioLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("  ", FilterOperator.EQ, "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void operadorNuloLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("nombre", null, "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void operadorEscalarSinValorLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("nombre", FilterOperator.EQ, null), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
        assertThat(ex.getField()).isEqualTo("nombre");
    }

    @Test
    void operadorUnarioConValorLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("nombre", FilterOperator.IS_NULL, "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
    }

    @Test
    void operadorEscalarConSegundoValorLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("nombre", FilterOperator.EQ, "a", "b"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
    }

    @Test
    void betweenSinSegundoValorLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("precio", FilterOperator.BETWEEN, "1"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void betweenConSegundoValorVacioLanzaFilterException()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("precio", FilterOperator.BETWEEN, "1", " "), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    // ---------------- construccion valida ----------------

    @Test
    void construyeCondicionEscalar()
    {
        FilterCondition condition = new FilterCondition("nombre", FilterOperator.EQ, "Juan");

        assertThat(condition.getField()).isEqualTo("nombre");
        assertThat(condition.getOperator()).isEqualTo(FilterOperator.EQ);
        assertThat(condition.getValue()).isEqualTo("Juan");
        assertThat(condition.getValue2()).isNull();
    }

    @Test
    void construyeCondicionUnaria()
    {
        FilterCondition condition = new FilterCondition("descripcion", FilterOperator.IS_NULL, null);

        assertThat(condition.getOperator()).isEqualTo(FilterOperator.IS_NULL);
        assertThat(condition.getValue()).isNull();
        assertThat(condition.getValue2()).isNull();
    }

    @Test
    void construyeCondicionBetween()
    {
        FilterCondition condition = new FilterCondition("precio", FilterOperator.BETWEEN, "1", "10");

        assertThat(condition.getValue()).isEqualTo("1");
        assertThat(condition.getValue2()).isEqualTo("10");
    }

    @Test
    void aceptaValoresNoString()
    {
        FilterCondition condition = new FilterCondition("activo", FilterOperator.EQ, Boolean.TRUE);

        assertThat(condition.getValue()).isEqualTo(true);
    }

    // ---------------- igualdad y representacion ----------------

    @Test
    void igualdadPorValor()
    {
        FilterCondition first = new FilterCondition("precio", FilterOperator.GTE, "10");
        FilterCondition second = new FilterCondition("precio", FilterOperator.GTE, "10");

        assertThat(first).isEqualTo(second);
        assertThat(first).hasSameHashCodeAs(second);
    }

    @Test
    void distintoOperadorNoEsIgual()
    {
        FilterCondition first = new FilterCondition("precio", FilterOperator.GTE, "10");
        FilterCondition second = new FilterCondition("precio", FilterOperator.GT, "10");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void distintoValorNoEsIgual()
    {
        FilterCondition first = new FilterCondition("precio", FilterOperator.GTE, "10");
        FilterCondition second = new FilterCondition("precio", FilterOperator.GTE, "11");

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void noEsIgualANuloNiAOtroTipo()
    {
        FilterCondition condition = new FilterCondition("precio", FilterOperator.GTE, "10");

        assertThat(condition).isNotEqualTo(null);
        assertThat(condition).isNotEqualTo("precio");
    }

    @Test
    void toStringIncluyeOperadorCampoYValor()
    {
        FilterCondition condition = new FilterCondition("precio", FilterOperator.GTE, "10");

        assertThat(condition).hasToString("GTE precio 10");
    }

    @Test
    void toStringDeBetweenIncluyeAmbosValores()
    {
        FilterCondition condition = new FilterCondition("precio", FilterOperator.BETWEEN, "1", "10");

        assertThat(condition).hasToString("BETWEEN precio 1 .. 10");
    }
}
