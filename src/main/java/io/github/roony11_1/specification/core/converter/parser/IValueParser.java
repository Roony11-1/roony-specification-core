package io.github.roony11_1.specification.core.converter.parser;

/**
 * Estrategia de conversion para uno o varios tipos destino.
 * <p>
 * Registrar un tipo nuevo (por ejemplo {@code BigDecimal}) consiste en añadir
 * una implementacion, sin tocar {@link io.github.roony11_1.specification.core.converter.DefaultValueConverter}.
 */
public interface IValueParser
{
    boolean supports(Class<?> targetType);

    Object parse(Class<?> targetType, String value);
}
