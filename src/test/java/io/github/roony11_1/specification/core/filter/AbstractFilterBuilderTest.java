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

        assertThatThrownBy(() -> builder.withWhen(false, null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void nulosToleradosSonDocumentadosComoAusentes()
    {
        DummyBuilder builder = new DummyBuilder()
            .withConditions((java.util.List<FilterCondition>) null)
            .withConditions((FilterConditions) null)
            .withExpression(null)
            .withFilterable(null);

        assertThat(builder.build()).isEqualTo(FilterExpression.and());
    }
}
