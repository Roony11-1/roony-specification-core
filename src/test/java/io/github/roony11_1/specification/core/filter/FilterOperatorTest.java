package io.github.roony11_1.specification.core.filter;

import java.util.Locale;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class FilterOperatorTest
{
    @ParameterizedTest
    @CsvSource({
        "EQ, 1",
        "NE, 1",
        "LIKE, 1",
        "ILIKE, 1",
        "GT, 1",
        "GTE, 1",
        "LT, 1",
        "LTE, 1",
        "IN, 1",
        "BETWEEN, 2",
        "IS_NULL, 0",
        "IS_NOT_NULL, 0"
    })
    void valueCountEsLaAridadDelOperador(FilterOperator operator, int expected)
    {
        assertThat(operator.valueCount()).isEqualTo(expected);
    }

    @Test
    void losUnariosConsumenCeroValores()
    {
        assertThat(FilterOperator.IS_NULL.isUnary()).isTrue();
        assertThat(FilterOperator.IS_NOT_NULL.isUnary()).isTrue();
        assertThat(FilterOperator.EQ.isUnary()).isFalse();
    }

    @Test
    void soloBetweenEsBinario()
    {
        assertThat(FilterOperator.BETWEEN.isBinary()).isTrue();
        assertThat(FilterOperator.IN.isBinary()).isFalse();
        assertThat(FilterOperator.EQ.isBinary()).isFalse();
    }

    // ---------------- fromToken ----------------

    @ParameterizedTest
    @ValueSource(strings = {"gt", "GT", "Gt", " gte ", "LIKE", "is_null"})
    void fromTokenAceptaMayusculasMinusculasYEspacios(String token)
    {
        assertThat(FilterOperator.fromToken(token)).isPresent();
    }

    @Test
    void fromTokenDevuelveElOperadorEsperado()
    {
        assertThat(FilterOperator.fromToken("gte")).contains(FilterOperator.GTE);
        assertThat(FilterOperator.fromToken("between")).contains(FilterOperator.BETWEEN);
    }

    @Test
    void fromTokenAceptaElAliasNeq()
    {
        assertThat(FilterOperator.fromToken("neq")).contains(FilterOperator.NE);
        assertThat(FilterOperator.fromToken("NEQ")).contains(FilterOperator.NE);
    }

    @Test
    void fromTokenAceptaElAliasEquals()
    {
        assertThat(FilterOperator.fromToken("equals")).contains(FilterOperator.EQ);
    }

    @Test
    void fromTokenNuloOVacioDevuelveEmpty()
    {
        assertThat(FilterOperator.fromToken(null)).isEmpty();
        assertThat(FilterOperator.fromToken("")).isEmpty();
        assertThat(FilterOperator.fromToken("   ")).isEmpty();
    }

    @Test
    void fromTokenDesconocidoDevuelveEmpty()
    {
        assertThat(FilterOperator.fromToken("foo")).isEmpty();
        assertThat(FilterOperator.fromToken("eqq")).isEmpty();
    }

    @Test
    void fromTokenNoDependeDelLocalePorDefecto()
    {
        Locale original = Locale.getDefault();

        try
        {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));

            Optional<FilterOperator> operator = FilterOperator.fromToken("in");

            assertThat(operator).contains(FilterOperator.IN);
        }
        finally
        {
            Locale.setDefault(original);
        }
    }
}
