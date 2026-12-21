package io.github.roony11_1.specification.core.parser.syntax;

import java.util.List;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;

/**
 * Sintaxis generica {@code operador|valor1|valor2}.
 * <p>
 * Es la forma nativa del core y la que usan los adaptadores para traducir la
 * sintaxis con dos puntos ({@code gte:100} se convierte en {@code gte|100}).
 */
public final class PipeSyntax implements IFilterSyntax
{
    @Override
    public boolean supports(String rawValue)
    {
        return FilterValueEscapes.hasUnescapedPipe(rawValue);
    }

    @Override
    public FilterCondition parse(String field, String rawValue)
    {
        List<String> parts = FilterValueEscapes.splitUnescaped(rawValue);
        String token = parts.get(0).trim();

        FilterOperator operator = FilterOperator.fromToken(token)
            .orElseThrow(() -> new FilterException(
                FilterErrorCode.INVALID_OPERATOR, field, "Operador inválido: " + token));

        if (operator.isUnary())
            return new FilterCondition(field, operator, null);

        String first = parts.size() > 1 ? parts.get(1) : null;

        if (operator.isBinary())
            return parseBinary(field, operator, parts, rawValue);

        if (isBlank(first))
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, field,
                "El operador " + operator + " requiere un valor: " + rawValue);

        if (parts.size() > 2)
            throw new FilterException(
                FilterErrorCode.INVALID_ARITY, field,
                "El operador " + operator + " admite un solo valor: " + rawValue);

        return new FilterCondition(field, operator, first);
    }

    private static FilterCondition parseBinary(
        String field, FilterOperator operator, List<String> parts, String rawValue)
    {
        if (parts.size() > 3)
            throw new FilterException(
                FilterErrorCode.INVALID_ARITY, field,
                "El operador " + operator + " requiere dos valores: " + rawValue);

        if (parts.size() < 3 || isBlank(parts.get(1)) || isBlank(parts.get(2)))
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, field,
                "El operador " + operator + " requiere dos valores: " + rawValue);

        return new FilterCondition(field, operator, parts.get(1), parts.get(2));
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
