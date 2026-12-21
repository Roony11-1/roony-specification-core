package io.github.roony11_1.specification.core.converter.parser;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Conversion de caracteres: acepta exactamente un caracter (tras trim).
 */
public final class CharacterValueParser implements IValueParser
{
    @Override
    public boolean supports(Class<?> targetType)
    {
        return targetType == Character.class || targetType == char.class;
    }

    @Override
    public Object parse(Class<?> targetType, String value)
    {
        String normalized = value.trim();

        if (normalized.length() != 1)
            throw new FilterException(
                FilterErrorCode.INVALID_VALUE,
                "Valor de caracter invalido: " + value + ". Usa exactamente un caracter");

        return normalized.charAt(0);
    }
}
