package io.github.roony11_1.specification.core.converter.parser;

import java.util.UUID;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Conversion de identificadores {@link UUID}.
 */
public final class UuidValueParser implements IValueParser
{
    @Override
    public boolean supports(Class<?> targetType)
    {
        return targetType == UUID.class;
    }

    @Override
    public Object parse(Class<?> targetType, String value)
    {
        try
        {
            return UUID.fromString(value.trim());
        }
        catch (IllegalArgumentException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_VALUE, "UUID inválido: " + value, e);
        }
    }
}
