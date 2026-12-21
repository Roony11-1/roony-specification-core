package io.github.roony11_1.specification.core.parser.syntax;

import java.util.ArrayList;
import java.util.List;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;

/**
 * Sintaxis {@code in:valor1,valor2,...}.
 * <p>
 * Forma historica: la forma canonica del core es {@code IN|valor1,valor2,...}
 * (ver {@link PipeSyntax}). Se mantiene por compatibilidad con
 * {@code roony-specification-query-params}.
 */
public final class InSyntax implements IFilterSyntax
{
    private static final String PREFIX = "in:";

    @Override
    public boolean supports(String rawValue)
    {
        return rawValue != null && rawValue.regionMatches(true, 0, PREFIX, 0, PREFIX.length());
    }

    @Override
    public FilterCondition parse(String field, String rawValue)
    {
        List<String> values = split(rawValue.substring(PREFIX.length()));

        if (values.isEmpty())
            throw new FilterException(FilterErrorCode.MISSING_VALUE, field, "El operador IN requiere al menos un valor: " + rawValue);

        for (String value : values)
        {
            if (value.isEmpty())
                throw new FilterException(FilterErrorCode.INVALID_COLLECTION, field, "Valor vacío en filtro IN: " + rawValue);
        }

        return new FilterCondition(field, FilterOperator.IN, values);
    }

    private static List<String> split(String values)
    {
        if (values == null || values.isBlank())
            return List.of();

        List<String> result = new ArrayList<>();

        for (String part : values.split(",", -1))
            result.add(part.trim());

        return result;
    }
}
