package io.github.roony11_1.specification.core.converter;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Valores ya tipados (construidos en codigo Java) a traves de
 * {@link IValueConverter#convertValue(Class, Object)} y
 * {@link IValueConverter#convertList(Class, Object)}.
 */
class TypedValueConverterTest
{
    enum Estado
    {
        ACTIVO, INACTIVO
    }

    private final IValueConverter converter = new DefaultValueConverter();

    // ---- convertValue ----

    @Test
    void devuelveTalCualSiYaEsDelTipoDestino()
    {
        Integer value = 120;

        assertThat(converter.convertValue(Integer.class, value)).isSameAs(value);
        assertThat(converter.convertValue(Estado.class, Estado.ACTIVO)).isSameAs(Estado.ACTIVO);

        LocalDate date = LocalDate.of(2026, 1, 1);
        assertThat(converter.convertValue(LocalDate.class, date)).isSameAs(date);
    }

    @Test
    void aceptaWrapperParaDestinoPrimitivo()
    {
        assertThat(converter.convertValue(int.class, 5)).isEqualTo(5);
        assertThat(converter.convertValue(long.class, 5L)).isEqualTo(5L);
    }

    @Test
    void convierteTextoComoAntes()
    {
        assertThat(converter.convertValue(Integer.class, "5")).isEqualTo(5);
        assertThat(converter.convertValue(Estado.class, "activo")).isEqualTo(Estado.ACTIVO);
    }

    @Test
    void convierteEntreTiposNumericosYATexto()
    {
        assertThat(converter.convertValue(Long.class, 5)).isEqualTo(5L);
        assertThat(converter.convertValue(String.class, 5)).isEqualTo("5");
    }

    @Test
    void nuloDevuelveNulo()
    {
        assertThat(converter.convertValue(Integer.class, null)).isNull();
    }

    // ---- convertList con Object ----

    @Test
    void coleccionTipadaSinPasarPorString()
    {
        assertThat(converter.convertList(Integer.class, List.of(1, 2, 3)))
            .containsExactly(1, 2, 3);
        assertThat(converter.convertList(Long.class, List.of(1L, 2L)))
            .containsExactly(1L, 2L);
        assertThat(converter.convertList(Estado.class, List.of(Estado.ACTIVO)))
            .containsExactly(Estado.ACTIVO);
    }

    @Test
    void coleccionDeTextosConvierteCadaElementoSinSepararPorComas()
    {
        assertThat(converter.convertList(Integer.class, List.of("1", "2")))
            .containsExactly(1, 2);
    }

    @Test
    void arrayYValorUnico()
    {
        assertThat(converter.convertList(Integer.class, new int[] {1, 2}))
            .containsExactly(1, 2);
        assertThat(converter.convertList(Integer.class, 7))
            .containsExactly(7);
    }

    @Test
    void cadenaSigueDelegandoEnLaSobrecargaTextual()
    {
        assertThat(converter.convertList(Integer.class, "1,2,3"))
            .containsExactly(1, 2, 3);
    }

    @Test
    void coleccionVaciaONulaEsMissingValue()
    {
        assertThatThrownBy(() -> converter.convertList(Integer.class, List.of()))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.MISSING_VALUE);

        assertThatThrownBy(() -> converter.convertList(Integer.class, (Object) null))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void elementoNuloEnColeccionEsInvalidCollection()
    {
        assertThatThrownBy(() -> converter.convertList(Integer.class, java.util.Arrays.asList(1, null)))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    // ---- FilterCondition con valores tipados ----

    @Test
    void inConColeccionVaciaFallaAlConstruir()
    {
        assertThatThrownBy(() -> new FilterCondition("id", FilterOperator.IN, List.of()))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void valoresTipadosSeConservanEnLaCondicion()
    {
        FilterCondition condition = new FilterCondition("precio", FilterOperator.GTE, 100);

        assertThat(condition.getValue()).isEqualTo(100);
        assertThat(condition).isEqualTo(new FilterCondition("precio", FilterOperator.GTE, 100));
    }
}
