package io.github.roony11_1.specification.core.converter.parser;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Set;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Conversion de tipos numericos, incluidos primitivos y {@link BigDecimal}.
 */
public final class NumberValueParser implements IValueParser
{
    private static final Set<Class<?>> SUPPORTED = Set.of(
        Integer.class, int.class,
        Long.class, long.class,
        Short.class, short.class,
        Byte.class, byte.class,
        Double.class, double.class,
        Float.class, float.class,
        BigDecimal.class,
        BigInteger.class);

    @Override
    public boolean supports(Class<?> targetType)
    {
        return targetType != null && SUPPORTED.contains(targetType);
    }

    @Override
    public Object parse(Class<?> targetType, String value)
    {
        String normalized = value.trim();

        try
        {
            if (targetType == Integer.class || targetType == int.class)
                return Integer.valueOf(normalized);

            if (targetType == Long.class || targetType == long.class)
                return Long.valueOf(normalized);

            if (targetType == Short.class || targetType == short.class)
                return Short.valueOf(normalized);

            if (targetType == Byte.class || targetType == byte.class)
                return Byte.valueOf(normalized);

            if (targetType == Double.class || targetType == double.class)
                return Double.valueOf(normalized);

            if (targetType == Float.class || targetType == float.class)
                return Float.valueOf(normalized);

            if (targetType == BigDecimal.class)
                return new BigDecimal(normalized);

            if (targetType == BigInteger.class)
                return new BigInteger(normalized);
        }
        catch (NumberFormatException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_VALUE,
                "Valor numérico inválido para " + targetType.getSimpleName() + ": " + value, e);
        }

        throw new FilterException(
            FilterErrorCode.UNSUPPORTED_TYPE, "Tipo numérico no soportado: " + targetType.getName());
    }
}
