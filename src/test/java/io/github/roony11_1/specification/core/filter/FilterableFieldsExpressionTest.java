package io.github.roony11_1.specification.core.filter;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilterableFieldsExpressionTest
{
    public record Producto(@Filterable String nombre, @Filterable(operators = FilterOperator.EQ) String estado, Integer secreto) {}

    private final FilterableFields fields = FilterableFields.of(Producto.class);

    private static FilterExpression cond(String field, FilterOperator op, Object value)
    {
        return FilterExpression.condition(new FilterCondition(field, op, value));
    }

    @Test
    void arbolConHojasValidasPasa()
    {
        FilterExpression e = FilterExpression.and(
            cond("nombre", FilterOperator.LIKE, "x"),
            FilterExpression.or(
                cond("estado", FilterOperator.EQ, "ACTIVO"),
                FilterExpression.not(cond("nombre", FilterOperator.EQ, "y"))));

        assertThatCode(() -> fields.validateExpression(e)).doesNotThrowAnyException();
    }

    @Test
    void vaciosPasan()
    {
        assertThatCode(() -> fields.validateExpression(FilterExpression.and())).doesNotThrowAnyException();
        assertThatCode(() -> fields.validateExpression(FilterExpression.or())).doesNotThrowAnyException();
    }

    @Test
    void campoNoFiltrableEnCualquierRama()
    {
        // hoja dentro de NOT
        assertThatThrownBy(() -> fields.validateExpression(FilterExpression.not(cond("secreto", FilterOperator.EQ, "x"))))
            .isInstanceOf(FilterException.class)
            .satisfies(ex -> org.assertj.core.api.Assertions.assertThat(((FilterException) ex).getCode())
                .isEqualTo(FilterErrorCode.INVALID_FIELD));

        // hoja dentro de OR anidado
        FilterExpression e = FilterExpression.and(
            cond("nombre", FilterOperator.EQ, "a"),
            FilterExpression.or(cond("nombre", FilterOperator.EQ, "b"), cond("secreto", FilterOperator.EQ, "x")));

        assertThatThrownBy(() -> fields.validateExpression(e)).isInstanceOf(FilterException.class);
    }

    @Test
    void operadorNoPermitidoEnCualquierRama()
    {
        // 'estado' solo EQ
        FilterExpression e = FilterExpression.or(cond("estado", FilterOperator.LIKE, "ACT"));

        assertThatThrownBy(() -> fields.validateExpression(e))
            .isInstanceOf(FilterException.class)
            .satisfies(ex -> org.assertj.core.api.Assertions.assertThat(((FilterException) ex).getCode())
                .isEqualTo(FilterErrorCode.INVALID_OPERATOR));
    }

    @Test
    void aliasResueltoEnHojas()
    {
        FilterableFields withAlias = FilterableFields.of(Producto.class, new FilterableModel()
        {
            @Override public Set<String> filterableFields() { return Set.of("nombre", "estado"); }
            @Override public java.util.Map<String, String> aliases() { return java.util.Map.of("name", "nombre"); }
            @Override public Set<FilterOperator> allowedOperators(String field) { return EnumSet.allOf(FilterOperator.class); }
        });

        FilterExpression e = FilterExpression.not(cond("name", FilterOperator.EQ, "x"));

        assertThatCode(() -> withAlias.validateExpression(e)).doesNotThrowAnyException();
    }

    @Test
    void nullRechazado()
    {
        assertThatThrownBy(() -> fields.validateExpression(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void validateFilterConditionIntacto()
    {
        assertThatCode(() -> fields.validate(new FilterCondition("nombre", FilterOperator.EQ, "x")))
            .doesNotThrowAnyException();
    }
}
