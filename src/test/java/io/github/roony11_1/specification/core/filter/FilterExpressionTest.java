package io.github.roony11_1.specification.core.filter;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilterExpressionTest
{
    private static FilterExpression cond(String field, FilterOperator op, Object value)
    {
        return FilterExpression.condition(new FilterCondition(field, op, value));
    }

    @Test
    void conditionHoja()
    {
        FilterCondition c = new FilterCondition("estado", FilterOperator.EQ, "ACTIVO");

        FilterExpression e = FilterExpression.condition(c);

        assertThat(e).isInstanceOf(FilterExpression.Condition.class);
        assertThat(((FilterExpression.Condition) e).condition()).isEqualTo(c);
        assertThat(FilterExpression.of(c)).isEqualTo(e);
    }

    @Test
    void conditionNullRechazada()
    {
        assertThatThrownBy(() -> FilterExpression.condition(null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void andOrNotVariantes()
    {
        FilterExpression a = cond("a", FilterOperator.EQ, "1");
        FilterExpression b = cond("b", FilterOperator.EQ, "2");

        FilterExpression and = FilterExpression.and(a, b);
        FilterExpression or = FilterExpression.or(List.of(a, b));
        FilterExpression not = FilterExpression.not(a);

        assertThat(and).isInstanceOf(FilterExpression.And.class);
        assertThat(((FilterExpression.And) and).children()).containsExactly(a, b);
        assertThat(or).isInstanceOf(FilterExpression.Or.class);
        assertThat(((FilterExpression.Or) or).children()).containsExactly(a, b);
        assertThat(not).isInstanceOf(FilterExpression.Not.class);
        assertThat(((FilterExpression.Not) not).child()).isEqualTo(a);
    }

    @Test
    void vacios()
    {
        assertThat(((FilterExpression.And) FilterExpression.and()).children()).isEmpty();
        assertThat(((FilterExpression.Or) FilterExpression.or()).children()).isEmpty();
        assertThat(((FilterExpression.And) FilterExpression.and(List.of())).children()).isEmpty();
        assertThat(((FilterExpression.Or) FilterExpression.or(List.of())).children()).isEmpty();
    }

    @Test
    void inmutableYSinNulls()
    {
        FilterExpression a = cond("a", FilterOperator.EQ, "1");
        List<FilterExpression> source = new ArrayList<>();
        source.add(a);

        FilterExpression.And and = (FilterExpression.And) FilterExpression.and(source);

        source.add(cond("b", FilterOperator.EQ, "2")); // no afecta

        assertThat(and.children()).containsExactly(a);
        assertThatThrownBy(() -> and.children().add(a)).isInstanceOf(UnsupportedOperationException.class);

        assertThatThrownBy(() -> FilterExpression.and(a, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FilterExpression.or((FilterExpression) null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FilterExpression.or(java.util.Arrays.asList(a, null)))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FilterExpression.not(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void filterConditionsToExpressionEsAnd()
    {
        FilterCondition c1 = new FilterCondition("a", FilterOperator.EQ, "1");
        FilterCondition c2 = new FilterCondition("b", FilterOperator.EQ, "2");

        FilterExpression e = FilterConditions.of(c1, c2).toExpression();

        assertThat(e).isEqualTo(FilterExpression.and(
            FilterExpression.condition(c1), FilterExpression.condition(c2)));

        // lista vacia => And vacio (verdadero)
        assertThat(FilterConditions.of().toExpression())
            .isEqualTo(FilterExpression.and());
    }

    @Test
    void xorDerivableConAndOrNot()
    {
        FilterExpression a = cond("a", FilterOperator.EQ, "1");
        FilterExpression b = cond("b", FilterOperator.EQ, "1");

        // a XOR b == (a AND NOT b) OR (NOT a AND b)
        FilterExpression xor = FilterExpression.or(
            FilterExpression.and(a, FilterExpression.not(b)),
            FilterExpression.and(FilterExpression.not(a), b));

        assertThat(xor).isNotNull();
    }
}
