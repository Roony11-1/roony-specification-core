package io.github.roony11_1.specification.core.filter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

    @ParameterizedTest
    @ValueSource(strings = {".nombre", "nombre.", "categoria..nombre", " categoria.nombre",
        "categoria .nombre", "categoria. nombre", "categoria.nombre "})
    void campoConRutaInvalidaLanzaFilterException(String field)
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition(field, FilterOperator.EQ, "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(ex.getField()).isEqualTo(field);
    }

    @Test
    void campoAnidadoValidoConstruye()
    {
        FilterCondition condition = new FilterCondition("categoria.nombre", FilterOperator.EQ, "Audio");

        assertThat(condition.getField()).isEqualTo("categoria.nombre");
    }

    @Test
    void whereValidaElCampoIgualQueElConstructor()
    {
        FilterException ex = catchThrowableOfType(
            () -> FilterCondition.where("categoria..nombre"), FilterException.class);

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

    // ---------------- IN normalizado y accesores ----------------

    @Test
    void inDesdeCadenaSeNormalizaALista()
    {
        FilterCondition condition = new FilterCondition("id", FilterOperator.IN, "1, 2,3");

        assertThat(condition.getValue()).isEqualTo(java.util.List.of("1", "2", "3"));
        assertThat(condition.values()).containsExactly("1", "2", "3");
        // misma condicion construida desde la lista: igualdad por valor
        assertThat(condition).isEqualTo(new FilterCondition("id", FilterOperator.IN, java.util.List.of("1", "2", "3")));
    }

    @Test
    void inDesdeArraySeNormalizaALista()
    {
        FilterCondition condition = new FilterCondition("id", FilterOperator.IN, new Integer[] { 1, 2 });

        assertThat(condition.values()).containsExactly(1, 2);
    }

    @Test
    void inCopiaDefensivamenteLaColeccionDeEntrada()
    {
        java.util.List<Object> source = new java.util.ArrayList<>(java.util.List.of("a", "b"));
        FilterCondition condition = new FilterCondition("nombre", FilterOperator.IN, source);

        source.add("c");

        assertThat(condition.values()).containsExactly("a", "b");
        assertThatThrownByValuesInmutable(condition);
    }

    private static void assertThatThrownByValuesInmutable(FilterCondition condition)
    {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> condition.values().add("x"))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void inConElementoVacioFallaAlConstruir()
    {
        FilterException ex = catchThrowableOfType(
            () -> new FilterCondition("id", FilterOperator.IN, "1,,2"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    @Test
    void valuesSegunAridad()
    {
        assertThat(new FilterCondition("activo", FilterOperator.IS_NULL, null).values()).isEmpty();
        assertThat(new FilterCondition("nombre", FilterOperator.EQ, "x").values()).containsExactly("x");
        assertThat(new FilterCondition("precio", FilterOperator.BETWEEN, 1, 9).values()).containsExactly(1, 9);
    }

    @Test
    void requiredValueYRequiredSecondValue()
    {
        FilterCondition between = new FilterCondition("precio", FilterOperator.BETWEEN, 1, 9);

        assertThat(between.requiredValue()).isEqualTo(1);
        assertThat(between.requiredSecondValue()).isEqualTo(9);
        assertThat(org.assertj.core.api.Assertions.catchThrowableOfType(
            () -> new FilterCondition("activo", FilterOperator.IS_NULL, null).requiredValue(),
            FilterException.class).getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
        assertThat(org.assertj.core.api.Assertions.catchThrowableOfType(
            () -> new FilterCondition("nombre", FilterOperator.EQ, "x").requiredSecondValue(),
            FilterException.class).getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
    }

    @Test
    void isNestedDetectaRutaConPuntos()
    {
        assertThat(new FilterCondition("categoria.nombre", FilterOperator.EQ, "Audio").isNested()).isTrue();
        assertThat(new FilterCondition("nombre", FilterOperator.EQ, "x").isNested()).isFalse();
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
