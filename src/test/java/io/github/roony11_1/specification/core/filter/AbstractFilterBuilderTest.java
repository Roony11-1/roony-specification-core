package io.github.roony11_1.specification.core.filter;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AbstractFilterBuilderTest
{
    record Producto(
        @Filterable String nombre,
        @Filterable(operators = FilterOperator.EQ) String estado,
        String secreto)
    {
    }

    /** Adaptador minimo: valida allowlist y devuelve la expresion efectiva. */
    static final class DummyBuilder extends AbstractFilterBuilder<DummyBuilder>
    {
        @Override
        protected DummyBuilder self()
        {
            return this;
        }

        FilterExpression build()
        {
            validateEffectiveExpression();
            return effectiveExpression();
        }
    }

    @Test
    void effectiveExpressionCombinaCondicionesConExpresionEnAnd()
    {
        FilterCondition base = FilterCondition.where("estado").equalTo("ACTIVO");
        FilterCondition extra = FilterCondition.where("nombre").iLike("teclado");

        DummyBuilder builder = new DummyBuilder()
            .withCondition(base)
            .withExpression(FilterExpression.condition(extra));

        assertThat(builder.build()).isEqualTo(FilterExpression.and(
            FilterExpression.and(FilterExpression.condition(base)),
            FilterExpression.condition(extra)));
    }

    @Test
    void withFilterableRechazaCampoNoDeclaradoAlConstruir()
    {
        DummyBuilder builder = new DummyBuilder()
            .withFilterable(FilterableFields.of(Producto.class))
            .withCondition(FilterCondition.where("secreto").equalTo("x"));

        assertThatThrownBy(builder::build)
            .isInstanceOfSatisfying(FilterException.class, ex ->
                assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD));
    }

    @Test
    void withFilterableRechazaOperadorNoPermitidoAlConstruir()
    {
        DummyBuilder builder = new DummyBuilder()
            .withFilterable(FilterableFields.of(Producto.class))
            .withCondition(FilterCondition.where("estado").iLike("ACT"));

        assertThatThrownBy(builder::build)
            .isInstanceOfSatisfying(FilterException.class, ex ->
                assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR));
    }

    @Test
    void withFilterableAceptaCampoYOperadorPermitidos()
    {
        DummyBuilder builder = new DummyBuilder()
            .withFilterable(FilterableFields.of(Producto.class))
            .withCondition(FilterCondition.where("estado").equalTo("ACTIVO"))
            .withWhen("tec", s -> !s.isBlank(), FilterCondition.where("nombre")::iLike);

        assertThat(builder.build()).isEqualTo(FilterExpression.and(
            FilterExpression.condition(FilterCondition.where("estado").equalTo("ACTIVO")),
            FilterExpression.condition(FilterCondition.where("nombre").iLike("tec"))));
    }

    @Test
    void withWhenBooleanoExigeProveedorAunqueEsteDeshabilitado()
    {
        DummyBuilder builder = new DummyBuilder();

        assertThatThrownBy(() -> builder.withWhen(false, (java.util.function.Supplier<FilterCondition>) null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void withFilterableAceptaClaseDeEntidad()
    {
        DummyBuilder builder = new DummyBuilder()
            .withFilterable(Producto.class)
            .equalTo("estado", "ACTIVO")
            .iLike("nombre", "tec");

        assertThat(builder.build()).isEqualTo(FilterExpression.and(
            FilterExpression.condition(FilterCondition.where("estado").equalTo("ACTIVO")),
            FilterExpression.condition(FilterCondition.where("nombre").iLike("tec"))));
    }

    @Test
    void withFilterableAceptaModeloExplicito()
    {
        FilterableModel model = FilterableModel.of("nombre");

        DummyBuilder builder = new DummyBuilder()
            .withFilterable(Producto.class, model)
            .equalTo("estado", "ACTIVO");

        assertThatThrownBy(builder::build)
            .isInstanceOfSatisfying(FilterException.class, ex ->
                assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD));
    }

    @Test
    void capaDeAltoNivelAgregaTodasLasCondicionesAlBuilder()
    {
        DummyBuilder builder = new DummyBuilder()
            .equalTo("a", "1")
            .notEqualTo("b", "2")
            .greaterThan("c", "3")
            .greaterThanOrEqualTo("d", "4")
            .lessThan("e", "5")
            .lessThanOrEqualTo("f", "6")
            .between("g", "7", "8")
            .in("h", java.util.List.of("9", "10"))
            .in("i", "11", "12")
            .isNull("j")
            .isNotNull("k")
            .like("l", "x")
            .iLike("m", "y");

        assertThat(builder.build()).isEqualTo(FilterExpression.and(
            FilterExpression.condition(new FilterCondition("a", FilterOperator.EQ, "1")),
            FilterExpression.condition(new FilterCondition("b", FilterOperator.NE, "2")),
            FilterExpression.condition(new FilterCondition("c", FilterOperator.GT, "3")),
            FilterExpression.condition(new FilterCondition("d", FilterOperator.GTE, "4")),
            FilterExpression.condition(new FilterCondition("e", FilterOperator.LT, "5")),
            FilterExpression.condition(new FilterCondition("f", FilterOperator.LTE, "6")),
            FilterExpression.condition(new FilterCondition("g", FilterOperator.BETWEEN, "7", "8")),
            FilterExpression.condition(new FilterCondition("h", FilterOperator.IN, java.util.List.of("9", "10"))),
            FilterExpression.condition(new FilterCondition("i", FilterOperator.IN, java.util.List.of("11", "12"))),
            FilterExpression.condition(new FilterCondition("j", FilterOperator.IS_NULL, null)),
            FilterExpression.condition(new FilterCondition("k", FilterOperator.IS_NOT_NULL, null)),
            FilterExpression.condition(new FilterCondition("l", FilterOperator.LIKE, "x")),
            FilterExpression.condition(new FilterCondition("m", FilterOperator.ILIKE, "y"))));
    }

    @Test
    void withWhenDeAltoNivelAplicaSoloCuandoCorresponde()
    {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();

        DummyBuilder builder = new DummyBuilder()
            .withWhen((String) null, s -> !s.isBlank(), (b, v) -> b.equalTo("nombre", v))
            .withWhen("  ", s -> !s.isBlank(), (b, v) -> b.equalTo("nombre", v))
            .withWhen("Ana", s -> !s.isBlank(), (b, v) -> {
                calls.incrementAndGet();
                b.equalTo("nombre", v);
            })
            .withWhen(false, b -> b.between("precio", 1, 2))
            .withWhen(true, b -> b.between("precio", 3, 4));

        assertThat(calls.get()).isEqualTo(1);
        assertThat(builder.build()).isEqualTo(FilterExpression.and(
            FilterExpression.condition(FilterCondition.where("nombre").equalTo("Ana")),
            FilterExpression.condition(FilterCondition.where("precio").between(3, 4))));
    }

    @Test
    void withWhenCompactoOmiteNulosYBlancosYRespetaFalsy()
    {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();

        DummyBuilder builder = new DummyBuilder()
            .withWhen((String) null, (b, v) -> {
                calls.incrementAndGet();
                b.equalTo("nombre", v);
            })
            .withWhen("", (b, v) -> {
                calls.incrementAndGet();
                b.equalTo("nombre", v);
            })
            .withWhen("  ", (b, v) -> {
                calls.incrementAndGet();
                b.equalTo("nombre", v);
            })
            .withWhen("Ana", (b, v) -> {
                calls.incrementAndGet();
                b.equalTo("nombre", v);
            })
            .withWhen(false, (b, v) -> b.equalTo("destacado", v))
            .withWhen(0, (b, v) -> b.greaterThan("stock", v));

        assertThat(calls.get()).isEqualTo(1);
        assertThat(builder.build()).isEqualTo(FilterExpression.and(
            FilterExpression.condition(FilterCondition.where("nombre").equalTo("Ana")),
            FilterExpression.condition(FilterCondition.where("destacado").equalTo(false)),
            FilterExpression.condition(FilterCondition.where("stock").greaterThan(0))));
    }

    @Test
    void withWhenCompactoExigeAccionAunqueElValorSeaNulo()
    {
        DummyBuilder builder = new DummyBuilder();

        assertThatThrownBy(() -> builder.withWhen((String) null, (java.util.function.BiConsumer<DummyBuilder, ? super String>) null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void nulosToleradosSonDocumentadosComoAusentes()
    {
        DummyBuilder builder = new DummyBuilder()
            .withConditions((java.util.List<FilterCondition>) null)
            .withConditions((FilterConditions) null)
            .withExpression(null)
            .withFilterable((FilterableFields) null);

        assertThat(builder.build()).isEqualTo(FilterExpression.and());
    }
}
