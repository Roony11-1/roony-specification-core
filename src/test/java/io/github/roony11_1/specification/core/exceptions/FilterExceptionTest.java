package io.github.roony11_1.specification.core.exceptions;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class FilterExceptionTest
{
    @Test
    void constructorSimpleConservaElMensajeHistorico()
    {
        FilterException ex = new FilterException("algo falló");

        assertThat(ex).hasMessage("Error en filtro: algo falló");
        assertThat(ex.getCode()).isNull();
        assertThat(ex.getField()).isNull();
        assertThat(ex.getDetail()).isEqualTo("algo falló");
    }

    @Test
    void constructorConCausaConservaLaCausa()
    {
        IllegalStateException cause = new IllegalStateException("boom");
        FilterException ex = new FilterException("algo falló", cause);

        assertThat(ex).hasCause(cause);
        assertThat(ex.getCause()).isSameAs(cause);
    }

    @Test
    void constructorConCodigoIncluyeElCodigoEnElMensaje()
    {
        FilterException ex = new FilterException(
            FilterErrorCode.INVALID_OPERATOR, "Operador inválido: foo");

        assertThat(ex).hasMessageContaining("[INVALID_OPERATOR]");
        assertThat(ex).hasMessageContaining("Operador inválido: foo");
        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
        assertThat(ex.getField()).isNull();
    }

    @Test
    void constructorConCampoIncluyeElCampoEnElMensaje()
    {
        FilterException ex = new FilterException(
            FilterErrorCode.INVALID_FIELD, "precio", "Campo inválido");

        assertThat(ex).hasMessageContaining("precio");
        assertThat(ex.getField()).isEqualTo("precio");
        assertThat(ex.getDetail()).isEqualTo("Campo inválido");
    }

    @Test
    void constructorConCausaYCampoConservaLaCausa()
    {
        RuntimeException cause = new RuntimeException("boom");
        FilterException ex = new FilterException(
            FilterErrorCode.INVALID_VALUE, "precio", "Valor inválido", cause);

        assertThat(ex.getCause()).isSameAs(cause);
        assertThat(ex.getField()).isEqualTo("precio");
    }

    @Test
    void campoEnBlancoNoSeIncluyeEnElMensaje()
    {
        FilterException ex = new FilterException(
            FilterErrorCode.INVALID_VALUE, "  ", "Valor inválido");

        assertThat(ex).hasMessage("Error en filtro [INVALID_VALUE]: Valor inválido");
    }

    @Test
    void withFieldCompletaElCampoCuandoFalta()
    {
        FilterException original = new FilterException(
            FilterErrorCode.INVALID_VALUE, "Valor inválido");

        FilterException enriched = original.withField("precio");

        assertThat(enriched.getField()).isEqualTo("precio");
        assertThat(enriched.getCode()).isEqualTo(FilterErrorCode.INVALID_VALUE);
        assertThat(enriched.getDetail()).isEqualTo("Valor inválido");
        assertThat(enriched).hasMessageContaining("precio");
    }

    @Test
    void withFieldNoSobrescribeUnCampoExistente()
    {
        FilterException original = new FilterException(
            FilterErrorCode.INVALID_VALUE, "precio", "Valor inválido");

        assertThat(original.withField("otro")).isSameAs(original);
    }

    @Test
    void withFieldNuloDevuelveLaMismaInstancia()
    {
        FilterException original = new FilterException(
            FilterErrorCode.INVALID_VALUE, "Valor inválido");

        assertThat(original.withField(null)).isSameAs(original);
    }

    @Test
    void detailNuloLanzaNullPointerException()
    {
        assertThat(catchThrowableOfType(
            () -> new FilterException(FilterErrorCode.INVALID_VALUE, null),
            NullPointerException.class)).isNotNull();
    }
}
