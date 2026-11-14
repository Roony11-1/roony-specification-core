package io.github.roony11_1.specification.core.converter.parser;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Conversion booleana estricta: solo acepta {@code true} y {@code false}, sin
 * distinguir mayusculas.
 */
public final class BooleanValueParser implements IValueParser
{
    @Override
    public boolean supports(Class<?> targetType)
    {
        return targetType == Boolean.class || targetType == boolean.class;
    }

    @Override
    public Object parse(Class<?> targetType, String value)
    {
        String normalized = value.trim();

        if ("true".equalsIgnoreCase(normalized))
            return Boolean.TRUE;

        if ("false".equalsIgnoreCase(normalized))
            return Boolean.FALSE;

        throw new FilterException(
            FilterErrorCode.INVALID_VALUE,
            "Valor booleano inválido: " + value + ". Usa true o false");
    }
}
