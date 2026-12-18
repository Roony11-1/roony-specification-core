package io.github.roony11_1.specification.core.memory;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.core.filter.FilterableFields;
import io.github.roony11_1.specification.core.filter.Filterable;
import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryFilterExpressionTest
{
    private final InMemoryFilter filter = new InMemoryFilter();

    public record Producto(@Filterable String nombre, @Filterable Integer precio, @Filterable String estado) {}

    private static final List<Producto> PRODUCTOS = List.of(
        new Producto("Teclado", 120, "ACTIVO"),
        new Producto("Mouse", 80, "INACTIVO"),
        new Producto("Monitor", 300, "ACTIVO"),
        new Producto("Teclado Pro", 220, "ACTIVO"));

    private static FilterExpression cond(String field, FilterOperator op, Object value)
    {
        return FilterExpression.condition(new FilterCondition(field, op, value));
    }

    private static FilterExpression cond2(String field, FilterOperator op, Object v1, Object v2)
    {
        return FilterExpression.condition(new FilterCondition(field, op, v1, v2));
    }

    @Test
    void andExplicito()
    {
        FilterExpression e = FilterExpression.and(
            cond("estado", FilterOperator.EQ, "ACTIVO"),
            cond("precio", FilterOperator.GTE, "100"));

        assertThat(filter.filter(PRODUCTOS, e)).extracting(Producto::nombre)
            .containsExactly("Teclado", "Monitor", "Teclado Pro");
    }

    @Test
    void orEntreCamposDistintos()
    {
        FilterExpression e = FilterExpression.or(
            cond("nombre", FilterOperator.LIKE, "Mouse"),
            cond("precio", FilterOperator.GTE, "300"));

        assertThat(filter.filter(PRODUCTOS, e)).extracting(Producto::nombre)
            .containsExactly("Mouse", "Monitor");
    }

    @Test
    void notNiegaSubexpresion()
    {
        FilterExpression e = FilterExpression.not(cond("estado", FilterOperator.EQ, "ACTIVO"));

        assertThat(filter.filter(PRODUCTOS, e)).extracting(Producto::nombre)
            .containsExactly("Mouse");
    }

    @Test
    void agrupacionORdentroAND()
    {
        // (nombre LIKE Teclado OR precio >= 300) AND estado=ACTIVO
        FilterExpression e = FilterExpression.and(
            FilterExpression.or(
                cond("nombre", FilterOperator.LIKE, "Teclado"),
                cond("precio", FilterOperator.GTE, "300")),
            cond("estado", FilterOperator.EQ, "ACTIVO"));

        assertThat(filter.filter(PRODUCTOS, e)).extracting(Producto::nombre)
            .containsExactly("Teclado", "Monitor", "Teclado Pro");
    }

    @Test
    void dobleNegacion()
    {
        FilterExpression inner = cond("estado", FilterOperator.EQ, "ACTIVO");

        assertThat(filter.filter(PRODUCTOS, FilterExpression.not(FilterExpression.not(inner))))
            .isEqualTo(filter.filter(PRODUCTOS, inner));
    }

    @Test
    void notDeOr()
    {
        // NOT (a OR b) == NOT a AND NOT b
        FilterExpression a = cond("estado", FilterOperator.EQ, "ACTIVO");
        FilterExpression b = cond("nombre", FilterOperator.LIKE, "Mouse");

        List<Producto> notOr = filter.filter(PRODUCTOS, FilterExpression.not(FilterExpression.or(a, b)));
        List<Producto> notAnotB = filter.filter(PRODUCTOS, FilterExpression.and(
            FilterExpression.not(a), FilterExpression.not(b)));

        assertThat(notOr).isEqualTo(notAnotB);
    }

    @Test
    void xorDerivado()
    {
        FilterExpression a = cond("estado", FilterOperator.EQ, "ACTIVO");
        FilterExpression b = cond("nombre", FilterOperator.LIKE, "Teclado");

        FilterExpression xor = FilterExpression.or(
            FilterExpression.and(a, FilterExpression.not(b)),
            FilterExpression.and(FilterExpression.not(a), b));

        // XOR: exactamente una cierta
        // Teclado(activo,teclado)->no ; Mouse(inactivo,no)->no ; Monitor(activo,no-teclado)->si ; Teclado Pro(activo,teclado)->no
        assertThat(filter.filter(PRODUCTOS, xor)).extracting(Producto::nombre)
            .containsExactly("Monitor");
    }

    @Test
    void andVacioVerdaderoOrVacioFalso()
    {
        assertThat(filter.filter(PRODUCTOS, FilterExpression.and())).hasSize(PRODUCTOS.size());
        assertThat(filter.filter(PRODUCTOS, FilterExpression.or())).isEmpty();
        assertThat(filter.filter(PRODUCTOS, FilterExpression.not(FilterExpression.or()))).hasSize(PRODUCTOS.size());
    }

    @Test
    void condicionSobreCampoNullEsUnknown3VL()
    {
        // Semantica SQL 3VL (igual que JPA/R2DBC): null => UNKNOWN y el
        // resultado final solo conserva TRUE, como un WHERE de SQL.
        List<Producto> items = List.of(new Producto("X", null, "ACTIVO"));

        FilterExpression precio = cond("precio", FilterOperator.GT, "0");

        assertThat(filter.filter(items, precio)).isEmpty();
        // NOT UNKNOWN = UNKNOWN => tambien se descarta (como SQL)
        assertThat(filter.filter(items, FilterExpression.not(precio))).isEmpty();
        // ... pero OR con IS_NULL explicito si incluye la fila
        assertThat(filter.filter(items, FilterExpression.or(
            precio, cond("precio", FilterOperator.IS_NULL, null)))).hasSize(1);
        // UNKNOWN AND FALSE = FALSE => NOT(...) es TRUE e incluye la fila
        assertThat(filter.filter(items, FilterExpression.not(FilterExpression.and(
            precio, cond("estado", FilterOperator.EQ, "OTRO"))))).hasSize(1);
        // UNKNOWN AND TRUE = UNKNOWN => NOT(...) tambien descarta
        assertThat(filter.filter(items, FilterExpression.not(FilterExpression.and(
            precio, cond("estado", FilterOperator.EQ, "ACTIVO"))))).isEmpty();
        // TRUE OR UNKNOWN = TRUE => incluye
        assertThat(filter.filter(items, FilterExpression.or(
            cond("estado", FilterOperator.EQ, "ACTIVO"), precio))).hasSize(1);
        // FALSE OR UNKNOWN = UNKNOWN => NOT(...) descarta
        assertThat(filter.filter(items, FilterExpression.not(FilterExpression.or(
            cond("estado", FilterOperator.EQ, "OTRO"), precio)))).isEmpty();
    }

    @Test
    void valoresYaTipadosNoPasanPorString()
    {
        // EQ con Integer tipado (el campo es Integer)
        assertThat(filter.filter(PRODUCTOS, cond("precio", FilterOperator.EQ, 120)))
            .extracting(Producto::nombre).containsExactly("Teclado");

        // IN con Collection tipada (antes: "[120, 220]" fallaba al convertir)
        assertThat(filter.filter(PRODUCTOS, cond("precio", FilterOperator.IN, List.of(120, 220))))
            .extracting(Producto::nombre).containsExactly("Teclado", "Teclado Pro");

        // BETWEEN con valores tipados
        assertThat(filter.filter(PRODUCTOS, cond2("precio", FilterOperator.BETWEEN, 100, 300)))
            .hasSize(3);
    }

    @Test
    void nullEnListaIgnorados()
    {
        List<Producto> items = new java.util.ArrayList<>();
        items.add(null);
        items.add(new Producto("X", 1, "ACTIVO"));

        assertThat(filter.filter(items, FilterExpression.and())).hasSize(1);
    }

    @Test
    void filterConditionsSigueSiendoAND()
    {
        FilterExpression e = FilterExpression.and(cond("precio", FilterOperator.GTE, "100"));
        assertThat(filter.filter(PRODUCTOS, e)).hasSize(3);
    }

    @Test
    void allowlistSeValidaSobreTodoElArbolAntesDeEvaluar()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        // 'secreto' no filtrable dentro de una rama OR no evaluada por short-circuit
        FilterExpression e = FilterExpression.or(
            cond("nombre", FilterOperator.LIKE, "ZZZ-no-match"),
            cond("secreto", FilterOperator.EQ, "x"));

        assertThatThrownBy(() -> filter.filter(PRODUCTOS, e, fields))
            .isInstanceOf(FilterException.class)
            .satisfies(ex -> assertThat(((FilterException) ex).getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD));
    }

    @Test
    void allowlistOperadorNoPermitidoEnRamaNot()
    {
        FilterableFields fields = FilterableFields.of(Producto.class, modelOnlyEqOnEstado());

        FilterExpression e = FilterExpression.not(cond("estado", FilterOperator.LIKE, "ACT"));

        assertThatThrownBy(() -> filter.filter(PRODUCTOS, e, fields))
            .isInstanceOf(FilterException.class)
            .satisfies(ex -> assertThat(((FilterException) ex).getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR));
    }

    @Test
    void allowlistValidaVaciosSinAbrirCampos()
    {
        FilterableFields fields = FilterableFields.of(Producto.class);

        // AND vacio / OR vacio no requieren campos
        assertThat(filter.filter(PRODUCTOS, FilterExpression.and(), fields)).hasSize(PRODUCTOS.size());
        assertThat(filter.filter(PRODUCTOS, FilterExpression.or(), fields)).isEmpty();
    }

    private static io.github.roony11_1.specification.core.filter.FilterableModel modelOnlyEqOnEstado()
    {
        return new io.github.roony11_1.specification.core.filter.FilterableModel()
        {
            @Override
            public java.util.Set<String> filterableFields()
            {
                return java.util.Set.of("nombre", "precio", "estado");
            }

            @Override
            public java.util.Set<FilterOperator> allowedOperators(String field)
            {
                return "estado".equals(field)
                    ? java.util.EnumSet.of(FilterOperator.EQ)
                    : java.util.EnumSet.allOf(FilterOperator.class);
            }
        };
    }

    @Test
    void nullsRechazados()
    {
        assertThatThrownBy(() -> filter.filter(PRODUCTOS, (FilterExpression) null))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> filter.filter(null, FilterExpression.and()))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void condicionBetweenEnHoja()
    {
        FilterExpression e = FilterExpression.and(cond2("precio", FilterOperator.BETWEEN, "100", "300"));
        assertThat(filter.filter(PRODUCTOS, e)).extracting(Producto::nombre)
            .containsExactly("Teclado", "Monitor", "Teclado Pro");
    }
}
