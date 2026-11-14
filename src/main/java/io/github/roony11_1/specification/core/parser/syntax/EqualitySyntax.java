package io.github.roony11_1.specification.core.parser.syntax;

import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterOperator;

/**
 * Ultimo eslabon de la cadena: un valor sin operador explicito es una igualdad.
 */
public final class EqualitySyntax implements IFilterSyntax
{
    @Override
    public boolean supports(String rawValue)
    {
        return true;
    }

    @Override
    public FilterCondition parse(String field, String rawValue)
    {
        return new FilterCondition(field, FilterOperator.EQ, FilterValueEscapes.unescape(rawValue));
    }
}
