package io.github.roony11_1.specification.core.memory;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.core.filter.Filterable;
import io.github.roony11_1.specification.core.filter.FilterableFields;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Paso 8 (opcional): defensa en profundidad con {@link FilterableFields} en
 * {@link InMemoryFilter}. Sin {@code FilterableFields}: comportamiento actual.
 */
class InMemoryFilterFilterableTest
{
    private final InMemoryFilter filter = new InMemoryFilter();

    private static final List<Producto> PRODUCTOS = List.of(
        new Producto("Teclado", 120, "ACTIVO"),
        new Producto("Mouse", 80, "INACTIVO"),
        new Producto("Monitor", 300, "ACTIVO"));

    // ---------------- con FilterableFields ----------------

    @Test
    void conFilterableFieldsFiltraCampoFiltrableConOperadorPermitido()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        List<Producto> result = filter.filter(PRODUCTOS,
            FilterConditions.of(new FilterCondition("nombre", FilterOperator.LIKE, "Teclado")),
            fields);

        assertThat(result).extracting(Producto::nombre).containsExactly("Teclado");
    }

    @Test
    void conFilterableFieldsRechazaCampoNoFiltrableInvalidField()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        // `precio` existe en el tipo pero no es @Filterable => default-deny
        assertThatThrownBy(() -> filter.filter(PRODUCTOS,
            FilterConditions.of(new FilterCondition("precio", FilterOperator.GTE, "100")),
            fields))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void conFilterableFieldsRechazaCampoNoFiltrableAunqueCampoExista()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        List<FilterCondition> conditions = List.of(new FilterCondition("precio", FilterOperator.EQ, "120"));

        assertThatThrownBy(() -> filter.filter(PRODUCTOS, conditions, fields))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void conFilterableFieldsRechazaOperadorNoPermitidoInvalidOperator()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        // `estado` solo permite EQ; LIKE no permitido
        List<FilterCondition> conditions = List.of(new FilterCondition("estado", FilterOperator.LIKE, "ACTIVO"));

        assertThatThrownBy(() -> filter.filter(PRODUCTOS, conditions, fields))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void conFilterableFieldsOperadorPermitidoEqEnCampoRestringidoPasa()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        List<Producto> result = filter.filter(PRODUCTOS,
            FilterConditions.of(new FilterCondition("estado", FilterOperator.EQ, "ACTIVO")),
            fields);

        assertThat(result).extracting(Producto::nombre).containsExactly("Teclado", "Monitor");
    }

    @Test
    void conFilterableFieldsSigueRechazandoCampoInexistenteInvalidField()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        // sin @Filterable y sin ser miembro => no filtrable (INVALID_FIELD por allowlist)
        List<FilterCondition> conditions = List.of(new FilterCondition("desconocido", FilterOperator.EQ, "x"));

        assertThatThrownBy(() -> filter.filter(PRODUCTOS, conditions, fields))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void conFilterableFieldsCondicionesVaciasDevuelveTodosLosNoNulos()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        List<Producto> result = filter.filter(PRODUCTOS, FilterConditions.of(), fields);

        assertThat(result).containsExactlyElementsOf(PRODUCTOS);
    }

    @Test
    void conFilterableFieldsCondicionNulaLanzaExcepcion()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);
        List<FilterCondition> conditions = new java.util.ArrayList<>();
        conditions.add(null);

        assertThatThrownBy(() -> filter.filter(PRODUCTOS, conditions, fields))
            .isInstanceOf(FilterException.class);
    }

    @Test
    void conFilterableFieldsOverloadListTambienValida()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        assertThatThrownBy(() -> filter.filter(PRODUCTOS,
            List.of(new FilterCondition("precio", FilterOperator.EQ, "120")),
            fields))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    // ---------------- sin FilterableFields: comportamiento actual ----------------

    @Test
    void sinFilterableFieldsCampoNoFiltrableSigueFuncionando()
    {
        // `precio` no es @Filterable, pero sin allowlist comportamiento actual intacto
        List<Producto> result = filter.filter(PRODUCTOS,
            FilterConditions.of(new FilterCondition("precio", FilterOperator.GTE, "100")));

        assertThat(result).extracting(Producto::nombre).containsExactly("Teclado", "Monitor");
    }

    @Test
    void sinFilterableFieldsOverloadExplicitoNullMantieneComportamientoActual()
    {
        FilterableFields nullFields = null;

        List<Producto> result = filter.filter(PRODUCTOS,
            FilterConditions.of(new FilterCondition("precio", FilterOperator.GTE, "100")),
            nullFields);

        assertThat(result).extracting(Producto::nombre).containsExactly("Teclado", "Monitor");
    }

    @Test
    void sinFilterableFieldsOperadorNoRestringidoFunciona()
    {
        // sin allowlist, NE sobre `estado` funciona aunque en el modelo sea EQ-only
        List<Producto> result = filter.filter(PRODUCTOS,
            FilterConditions.of(new FilterCondition("estado", FilterOperator.NE, "ACTIVO")));

        assertThat(result).extracting(Producto::nombre).containsExactly("Mouse");
    }

    @Test
    void sinFilterableFieldsCampoInexistenteSigueLanzandoInvalidField()
    {
        assertThatThrownBy(() -> filter.filter(PRODUCTOS,
            FilterConditions.of(new FilterCondition("desconocido", FilterOperator.EQ, "x"))))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    // ---------------- modelo de prueba ----------------

    record Producto(
        @Filterable String nombre,
        Integer precio,
        @Filterable(operators = FilterOperator.EQ) String estado)
    {
    }
}
