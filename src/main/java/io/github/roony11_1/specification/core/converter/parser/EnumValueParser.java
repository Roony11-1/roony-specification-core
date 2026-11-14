package io.github.roony11_1.specification.core.converter.parser;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Conversion de enums por nombre, con tolerancia a mayusculas y minusculas.
 */
public final class EnumValueParser implements IValueParser
{
    @Override
    public boolean supports(Class<?> targetType)
    {
        return targetType != null && targetType.isEnum();
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public Object parse(Class<?> targetType, String value)
    {
        String normalized = value.trim();
        Class<? extends Enum> enumType = (Class<? extends Enum>) targetType;
        Object[] constants = enumType.getEnumConstants();

        for (Object constant : constants)
        {
            if (((Enum) constant).name().equals(normalized))
                return constant;
        }

        for (Object constant : constants)
        {
            if (((Enum) constant).name().equalsIgnoreCase(normalized))
                return constant;
        }

        throw new FilterException(
            FilterErrorCode.INVALID_VALUE,
            "Valor inválido para enum " + targetType.getSimpleName() + ": " + value);
    }
}
