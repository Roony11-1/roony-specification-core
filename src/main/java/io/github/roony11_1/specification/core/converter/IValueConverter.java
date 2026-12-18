package io.github.roony11_1.specification.core.converter;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Contrato de conversion de los valores de un filtro al tipo Java esperado
 * por el adaptador de persistencia.
 * <p>
 * Los metodos historicos ({@link #convert(Class, String)} y
 * {@link #convertList(Class, String)}) reciben el valor textual (query
 * params). Los metodos por defecto {@link #convertValue(Class, Object)} y
 * {@link #convertList(Class, Object)} aceptan ademas valores ya tipados
 * (construidos en codigo Java): si el valor ya es del tipo destino se
 * devuelve tal cual, sin ida y vuelta por {@code String}. Una
 * implementacion que solo implemente los metodos historicos hereda el
 * comportamiento tipado sin cambios.
 */
public interface IValueConverter
{
    /**
     * Convierte un valor escalar textual. Devuelve {@code null} si el valor
     * es nulo o vacio.
     */
    Object convert(Class<?> targetType, String value);

    /**
     * Convierte una lista separada por comas, usada por el operador IN.
     */
    List<Object> convertList(Class<?> targetType, String value);

    /**
     * Convierte un valor escalar ya tipado (u otro valor textual) al tipo
     * destino. {@code null} devuelve {@code null}. Si {@code value} ya es una
     * instancia del tipo destino (o de su wrapper cuando el destino es
     * primitivo) se devuelve sin convertir; en caso contrario se delega en
     * {@link #convert(Class, String)} con su representacion textual.
     */
    default Object convertValue(Class<?> targetType, Object value)
    {
        if (value == null)
            return null;

        if (targetType == null || targetType == Object.class)
            return value;

        if (targetType == String.class)
            return value instanceof String text ? text : String.valueOf(value);

        if (box(targetType).isInstance(value))
            return value;

        return convert(targetType, String.valueOf(value));
    }

    /**
     * Convierte los valores del operador IN aceptando una cadena separada
     * por comas (delegando en {@link #convertList(Class, String)}), una
     * {@link Collection}, un array o un unico valor escalar. Cada elemento
     * se convierte con {@link #convertValue(Class, Object)}; los elementos
     * de una coleccion tipada <b>no</b> se vuelven a separar por comas.
     *
     * @throws FilterException {@code MISSING_VALUE} si el valor es nulo o
     *         la coleccion esta vacia; {@code INVALID_COLLECTION} si algun
     *         elemento es nulo
     */
    default List<Object> convertList(Class<?> targetType, Object value)
    {
        if (value == null)
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, "El filtro IN requiere al menos un valor");

        if (value instanceof String text)
            return convertList(targetType, text);

        List<Object> elements = new ArrayList<>();

        if (value instanceof Collection<?> collection)
        {
            elements.addAll(collection);
        }
        else if (value.getClass().isArray())
        {
            int length = Array.getLength(value);

            for (int i = 0; i < length; i++)
                elements.add(Array.get(value, i));
        }
        else
        {
            elements.add(value);
        }

        if (elements.isEmpty())
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, "El filtro IN requiere al menos un valor");

        List<Object> result = new ArrayList<>(elements.size());

        for (Object element : elements)
        {
            if (element == null)
                throw new FilterException(
                    FilterErrorCode.INVALID_COLLECTION, "Valor vacío en filtro IN: " + value);

            result.add(convertValue(targetType, element));
        }

        return result;
    }

    private static Class<?> box(Class<?> type)
    {
        if (type == int.class)
            return Integer.class;

        if (type == long.class)
            return Long.class;

        if (type == short.class)
            return Short.class;

        if (type == byte.class)
            return Byte.class;

        if (type == double.class)
            return Double.class;

        if (type == float.class)
            return Float.class;

        if (type == boolean.class)
            return Boolean.class;

        if (type == char.class)
            return Character.class;

        return type;
    }
}
