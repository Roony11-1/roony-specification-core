package io.github.roony11_1.specification.core.converter;

import java.util.List;

/**
 * Contrato de conversion de los valores textuales de un filtro al tipo Java
 * esperado por el adaptador de persistencia.
 */
public interface IValueConverter
{
    /**
     * Convierte un valor escalar. Devuelve {@code null} si el valor es nulo o
     * vacio.
     */
    Object convert(Class<?> targetType, String value);

    /**
     * Convierte una lista separada por comas, usada por el operador IN.
     */
    List<Object> convertList(Class<?> targetType, String value);
}
