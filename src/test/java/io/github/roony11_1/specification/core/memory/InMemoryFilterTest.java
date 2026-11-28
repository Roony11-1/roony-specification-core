package io.github.roony11_1.specification.core.memory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InMemoryFilterTest
{
    private final InMemoryFilter filter = new InMemoryFilter();

    private static final List<Producto> PRODUCTOS = List.of(
        new Producto("Teclado", 120, "ACTIVO", LocalDate.of(2024, 1, 10)),
        new Producto("Mouse", 80, "INACTIVO", LocalDate.of(2024, 3, 15)),
        new Producto("Monitor", 300, "ACTIVO", LocalDate.of(2023, 12, 1)),
        new Producto("Teclado Pro", 220, "ACTIVO", LocalDate.of(2025, 6, 20)));

    // ---------------- operadores ----------------

    @Test
    void eqFiltraPorIgualdad()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("estado", FilterOperator.EQ, "ACTIVO")));

        assertThat(result).extracting(Producto::nombre)
            .containsExactly("Teclado", "Monitor", "Teclado Pro");
    }

    @Test
    void neExcluyeElValorIndicado()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("estado", FilterOperator.NE, "ACTIVO")));

        assertThat(result).extracting(Producto::nombre).containsExactly("Mouse");
    }

    @Test
    void likeBuscaSubcadena()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("nombre", FilterOperator.LIKE, "Teclado")));

        assertThat(result).extracting(Producto::nombre).containsExactly("Teclado", "Teclado Pro");
    }

    @Test
    void ilikeIgnoraMayusculas()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("nombre", FilterOperator.ILIKE, "TECLADO")));

        assertThat(result).extracting(Producto::nombre).containsExactly("Teclado", "Teclado Pro");
    }

    @Test
    void gtGteLtLteComparanNumerosConvertidos()
    {
        assertThat(filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.GT, "200"))))
            .extracting(Producto::nombre).containsExactly("Monitor", "Teclado Pro");

        assertThat(filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.GTE, "120"))))
            .extracting(Producto::nombre).containsExactly("Teclado", "Monitor", "Teclado Pro");

        assertThat(filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.LT, "120"))))
            .extracting(Producto::nombre).containsExactly("Mouse");

        assertThat(filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.LTE, "120"))))
            .extracting(Producto::nombre).containsExactly("Teclado", "Mouse");
    }

    @Test
    void inAceptaValoresSeparadosPorComas()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("estado", FilterOperator.IN, "ACTIVO,INACTIVO")));

        assertThat(result).hasSize(4);
    }

    @Test
    void inAceptaColeccionDeValores()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.IN, List.of("80", "300"))));

        assertThat(result).extracting(Producto::nombre).containsExactly("Mouse", "Monitor");
    }

    @Test
    void betweenEsInclusivo()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.BETWEEN, "120", "220")));

        assertThat(result).extracting(Producto::nombre).containsExactly("Teclado", "Teclado Pro");
    }

    @Test
    void isNullEIsNotNullTrabajanConNulos()
    {
        List<Producto> items = new ArrayList<>(PRODUCTOS);
        items.add(new Producto(null, 50, "ACTIVO", null));

        assertThat(filter.filter(items, conditions(
            new FilterCondition("nombre", FilterOperator.IS_NULL, null))))
            .extracting(Producto::precio).containsExactly(50);

        assertThat(filter.filter(items, conditions(
            new FilterCondition("nombre", FilterOperator.IS_NOT_NULL, null))))
            .hasSize(4);
    }

    @Test
    void campoNuloNoCoincideConOperadoresConValor()
    {
        List<Producto> items = List.of(new Producto(null, 50, "ACTIVO", null));

        assertThat(filter.filter(items, conditions(
            new FilterCondition("nombre", FilterOperator.EQ, "Teclado")))).isEmpty();

        assertThat(filter.filter(items, conditions(
            new FilterCondition("nombre", FilterOperator.LIKE, "Teclado")))).isEmpty();
    }

    // ---------------- conversion de tipos ----------------

    @Test
    void convierteElValorAlTipoDelCampo()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.GTE, "120")));

        assertThat(result).hasSize(3);
    }

    @Test
    void convierteFechas()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("alta", FilterOperator.GTE, "2024-01-01")));

        assertThat(result).extracting(Producto::nombre)
            .containsExactly("Teclado", "Mouse", "Teclado Pro");
    }

    @Test
    void convierteEnums()
    {
        List<Tarea> tareas = List.of(
            new Tarea("a", Estado.PENDIENTE),
            new Tarea("b", Estado.HECHA),
            new Tarea("c", Estado.PENDIENTE));

        List<Tarea> result = filter.filter(tareas, conditions(
            new FilterCondition("estado", FilterOperator.EQ, "HECHA")));

        assertThat(result).extracting(Tarea::nombre).containsExactly("b");
    }

    @Test
    void convierteUuidYBigDecimal()
    {
        UUID id = UUID.randomUUID();

        List<Item> items = List.of(
            new Item(id, new BigDecimal("10.50")),
            new Item(UUID.randomUUID(), new BigDecimal("99.99")));

        List<Item> result = filter.filter(items, conditions(
            new FilterCondition("id", FilterOperator.EQ, id.toString()),
            new FilterCondition("importe", FilterOperator.LT, "50")));

        assertThat(result).containsExactly(items.get(0));
    }

    // ---------------- lectura de campos ----------------

    @Test
    void leeGettersYBooleanos()
    {
        List<Cuenta> cuentas = List.of(new Cuenta(true), new Cuenta(false));

        List<Cuenta> result = filter.filter(cuentas, conditions(
            new FilterCondition("activa", FilterOperator.EQ, "true")));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).isActiva()).isTrue();
    }

    @Test
    void leeRutasAnidadas()
    {
        List<Pedido> pedidos = List.of(
            new Pedido(new Direccion("Madrid")),
            new Pedido(new Direccion("Barcelona")),
            new Pedido(null));

        List<Pedido> result = filter.filter(pedidos, conditions(
            new FilterCondition("direccion.ciudad", FilterOperator.EQ, "Madrid")));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).direccion().ciudad()).isEqualTo("Madrid");
    }

    // ---------------- casos limite ----------------

    @Test
    void listaVaciaDeCondicionesDevuelveTodosLosElementosNoNulos()
    {
        List<Producto> items = new ArrayList<>(PRODUCTOS);
        items.add(null);

        List<Producto> result = filter.filter(items, new FilterConditions());

        assertThat(result).containsExactlyElementsOf(PRODUCTOS);
    }

    @Test
    void combinaVariasCondicionesConAnd()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("estado", FilterOperator.EQ, "ACTIVO"),
            new FilterCondition("precio", FilterOperator.GTE, "200")));

        assertThat(result).extracting(Producto::nombre).containsExactly("Monitor", "Teclado Pro");
    }

    @Test
    void conservaElOrdenYDevuelveListaInmutable()
    {
        List<Producto> result = filter.filter(PRODUCTOS, conditions(
            new FilterCondition("estado", FilterOperator.EQ, "ACTIVO")));

        assertThat(result).extracting(Producto::nombre)
            .containsExactly("Teclado", "Monitor", "Teclado Pro");
        assertThatThrownBy(() -> result.add(PRODUCTOS.get(0)))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void campoInexistenteLanzaFilterException()
    {
        assertThatThrownBy(() -> filter.filter(PRODUCTOS, conditions(
            new FilterCondition("desconocido", FilterOperator.EQ, "x"))))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getCode())
            .isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void valorNoConvertibleLanzaFilterExceptionConElCampo()
    {
        assertThatThrownBy(() -> filter.filter(PRODUCTOS, conditions(
            new FilterCondition("precio", FilterOperator.EQ, "abc"))))
            .isInstanceOf(FilterException.class)
            .extracting(e -> ((FilterException) e).getField())
            .isEqualTo("precio");
    }

    @Test
    void condicionNulaLanzaExcepcion()
    {
        List<FilterCondition> conditions = new ArrayList<>();
        conditions.add(null);

        assertThatThrownBy(() -> filter.filter(PRODUCTOS, conditions))
            .isInstanceOf(FilterException.class);
    }

    private static FilterConditions conditions(FilterCondition... conditions)
    {
        return FilterConditions.of(conditions);
    }

    // ---------------- modelos de prueba ----------------

    record Producto(String nombre, Integer precio, String estado, LocalDate alta)
    {
    }

    record Item(UUID id, BigDecimal importe)
    {
    }

    enum Estado
    {
        PENDIENTE,
        HECHA
    }

    record Tarea(String nombre, Estado estado)
    {
    }

    record Direccion(String ciudad)
    {
    }

    record Pedido(Direccion direccion)
    {
    }

    static final class Cuenta
    {
        private final boolean activa;

        Cuenta(boolean activa)
        {
            this.activa = activa;
        }

        public boolean isActiva()
        {
            return activa;
        }
    }
}
