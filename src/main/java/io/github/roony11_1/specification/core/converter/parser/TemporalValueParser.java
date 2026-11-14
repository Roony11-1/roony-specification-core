package io.github.roony11_1.specification.core.converter.parser;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Set;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Conversion de tipos temporales en formato ISO-8601.
 */
public final class TemporalValueParser implements IValueParser
{
    private static final Set<Class<?>> SUPPORTED = Set.of(
        LocalDate.class,
        LocalDateTime.class,
        LocalTime.class,
        Instant.class,
        OffsetDateTime.class);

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
            if (targetType == LocalDate.class)
                return LocalDate.parse(normalized);

            if (targetType == LocalDateTime.class)
                return LocalDateTime.parse(normalized);

            if (targetType == LocalTime.class)
                return LocalTime.parse(normalized);

            if (targetType == Instant.class)
                return Instant.parse(normalized);

            if (targetType == OffsetDateTime.class)
                return OffsetDateTime.parse(normalized);
        }
        catch (DateTimeParseException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_VALUE, formatHint(targetType, value), e);
        }

        throw new FilterException(
            FilterErrorCode.UNSUPPORTED_TYPE, "Tipo temporal no soportado: " + targetType.getName());
    }

    private static String formatHint(Class<?> targetType, String value)
    {
        if (targetType == LocalDate.class)
            return "Formato de fecha inválido: " + value + ". Use yyyy-MM-dd";

        if (targetType == LocalDateTime.class)
            return "Formato de fecha-hora inválido: " + value + ". Use yyyy-MM-ddTHH:mm:ss";

        if (targetType == LocalTime.class)
            return "Formato de hora inválido: " + value + ". Use HH:mm:ss";

        if (targetType == Instant.class)
            return "Formato de fecha-hora inválido: " + value + ". Use ISO-8601 (yyyy-MM-ddTHH:mm:ssZ)";

        return "Formato de fecha-hora inválido: " + value + ". Use ISO-8601 (yyyy-MM-ddTHH:mm:ss+HH:mm)";
    }
}
