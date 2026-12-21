package io.github.roony11_1.specification.core.converter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.github.roony11_1.specification.core.converter.parser.BooleanValueParser;
import io.github.roony11_1.specification.core.converter.parser.CharacterValueParser;
import io.github.roony11_1.specification.core.converter.parser.EnumValueParser;
import io.github.roony11_1.specification.core.converter.parser.IValueParser;
import io.github.roony11_1.specification.core.converter.parser.NumberValueParser;
import io.github.roony11_1.specification.core.converter.parser.TemporalValueParser;
import io.github.roony11_1.specification.core.converter.parser.UuidValueParser;
import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Conversor por defecto: delega en la primera {@link IValueParser} que soporte
 * el tipo destino.
 */
public final class DefaultValueConverter implements IValueConverter
{
    private final List<IValueParser> parsers;

    public DefaultValueConverter()
    {
        this(defaultParsers());
    }

    public DefaultValueConverter(List<IValueParser> parsers)
    {
        Objects.requireNonNull(parsers, "parsers must not be null");

        if (parsers.isEmpty())
            throw new FilterException(
                FilterErrorCode.UNSUPPORTED_TYPE, "La lista de conversores no puede estar vacía");

        this.parsers = List.copyOf(parsers);
    }

    public static List<IValueParser> defaultParsers()
    {
        return List.of(
            new NumberValueParser(),
            new BooleanValueParser(),
            new CharacterValueParser(),
            new EnumValueParser(),
            new TemporalValueParser(),
            new UuidValueParser());
    }

    @Override
    public Object convert(Class<?> targetType, String value)
    {
        if (value == null || value.isBlank())
            return null;

        if (targetType == null || targetType == Object.class || targetType == String.class)
            return value;

        for (IValueParser parser : parsers)
        {
            if (parser.supports(targetType))
                return parser.parse(targetType, value);
        }

        throw new FilterException(
            FilterErrorCode.UNSUPPORTED_TYPE, "Tipo no soportado: " + targetType.getName());
    }

    @Override
    public List<Object> convertList(Class<?> targetType, String value)
    {
        if (value == null || value.isBlank())
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, "El filtro IN requiere al menos un valor");

        String[] parts = value.split(",", -1);
        List<Object> result = new ArrayList<>(parts.length);

        for (String part : parts)
        {
            String trimmed = part.trim();

            if (trimmed.isEmpty())
                throw new FilterException(
                    FilterErrorCode.INVALID_COLLECTION, "Valor vacío en filtro IN: " + value);

            result.add(convert(targetType, trimmed));
        }

        return result;
    }
}
