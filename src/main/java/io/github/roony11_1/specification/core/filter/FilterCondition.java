package io.github.roony11_1.specification.core.filter;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Una condicion de filtrado inmutable: campo, operador y valores.
 * <p>
 * Valida su propio estado en el constructor, de modo que un
 * {@code FilterCondition} construido correctamente nunca rompe despues en un
 * adaptador de persistencia.
 */
public final class FilterCondition
{
    private final String field;
    private final FilterOperator operator;
    private final Object value;
    private final Object value2;

    public FilterCondition(String field, FilterOperator operator, Object value)
    {
        this(field, operator, value, null);
    }

    public FilterCondition(String field, FilterOperator operator, Object value, Object value2)
    {
        this.field = requireField(field);
        this.operator = requireOperator(operator);
        validateArity(this.operator, value, value2, this.field);
        this.value = normalizeValue(this.operator, value, this.field);
        this.value2 = value2;
    }

    public static FilterField where(String field)
    {
        return new FilterField(field);
    }

    static String requireField(String field)
    {
        if (field == null || field.isBlank())
            throw new FilterException(FilterErrorCode.INVALID_FIELD, field, "El campo del filtro no puede ser nulo o vacio");

        for (String segment : field.split("\\.", -1))
        {
            if (segment.isBlank() || !segment.equals(segment.trim()))
                throw new FilterException(FilterErrorCode.INVALID_FIELD, field,
                    "El campo del filtro no puede tener segmentos vacios ni espacios: " + field);
        }

        return field;
    }

    private static FilterOperator requireOperator(FilterOperator operator)
    {
        if (operator == null)
            throw new FilterException(FilterErrorCode.INVALID_OPERATOR, null, "El operador del filtro no puede ser nulo");

        return operator;
    }

    private static void validateArity(FilterOperator operator, Object value, Object value2, String field)
    {
        int expected = operator.valueCount();

        if (expected == 0 && (value != null || value2 != null))
            throw new FilterException(FilterErrorCode.INVALID_ARITY, field, "El operador " + operator + " no admite valores");

        if (expected >= 1 && isBlank(value))
            throw new FilterException(FilterErrorCode.MISSING_VALUE, field, "El operador " + operator + " requiere un valor");

        if (expected == 1 && value2 != null)
            throw new FilterException(FilterErrorCode.INVALID_ARITY, field, "El operador " + operator + " solo admite un valor");

        if (expected == 2 && isBlank(value2))
            throw new FilterException(FilterErrorCode.MISSING_VALUE, field, "El operador " + operator + " requiere dos valores");
    }

    private static boolean isBlank(Object value)
    {
        if (value == null)
            return true;

        if (value instanceof CharSequence text)
            return text.toString().isBlank();

        if (value instanceof Collection<?> collection)
            return collection.isEmpty();

        if (value.getClass().isArray())
            return Array.getLength(value) == 0;

        return false;
    }

    /**
     * Normaliza el valor de {@code IN} a una lista inmutable de elementos:
     * acepta una cadena separada por comas (forma historica), una
     * {@link Collection}, un array o un unico valor escalar. El resto de
     * operadores conserva el valor tal cual fue construido.
     */
    private static Object normalizeValue(FilterOperator operator, Object value, String field)
    {
        if (operator != FilterOperator.IN)
            return value;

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
        else if (value instanceof CharSequence text)
        {
            for (String part : text.toString().split(",", -1))
                elements.add(part.trim());
        }
        else
        {
            elements.add(value);
        }

        for (Object element : elements)
        {
            if (element == null || (element instanceof CharSequence chars && chars.toString().isBlank()))
                throw new FilterException(FilterErrorCode.INVALID_COLLECTION, field,
                    "El filtro IN no admite valores nulos ni vacios");
        }

        return List.copyOf(elements);
    }

    public String getField()
    {
        return field;
    }

    public FilterOperator getOperator()
    {
        return operator;
    }

    public Object getValue()
    {
        return value;
    }

    public Object getValue2()
    {
        return value2;
    }

    /**
     * Valores de la condicion segun la aridad del operador, como lista
     * inmutable: sin valores para unarios, uno para escalares, los elementos
     * para {@code IN} y dos para {@code BETWEEN}. Permite a los adaptadores
     * consumir la condicion sin repetir la logica de aridad.
     */
    public List<Object> values()
    {
        if (operator.isUnary())
            return List.of();

        if (operator == FilterOperator.IN)
            return List.copyOf((Collection<?>) value);

        if (operator.isBinary())
            return List.of(value, value2);

        return List.of(value);
    }

    /**
     * {@link #getValue()} para operadores con al menos un valor.
     *
     * @throws FilterException {@code INVALID_ARITY} si el operador es unario
     */
    public Object requiredValue()
    {
        if (operator.isUnary())
            throw new FilterException(FilterErrorCode.INVALID_ARITY, field,
                "El operador " + operator + " no admite valores");

        return value;
    }

    /**
     * {@link #getValue2()} para operadores binarios ({@code BETWEEN}).
     *
     * @throws FilterException {@code INVALID_ARITY} si el operador no es binario
     */
    public Object requiredSecondValue()
    {
        if (!operator.isBinary())
            throw new FilterException(FilterErrorCode.INVALID_ARITY, field,
                "El operador " + operator + " no admite un segundo valor");

        return value2;
    }

    /** {@code true} si el campo es una ruta anidada ({@code a.b}). */
    public boolean isNested()
    {
        return field.contains(".");
    }

    @Override
    public boolean equals(Object o)
    {
        if (this == o)
            return true;

        if (!(o instanceof FilterCondition that))
            return false;

        return Objects.equals(field, that.field)
            && operator == that.operator
            && Objects.deepEquals(value, that.value)
            && Objects.deepEquals(value2, that.value2);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(field, operator, deepHashCode(value), deepHashCode(value2));
    }

    private static int deepHashCode(Object value)
    {
        if (value == null)
            return 0;

        return value.getClass().isArray()
            ? java.util.Arrays.deepHashCode(new Object[] { value })
            : Objects.hashCode(value);
    }

    @Override
    public String toString()
    {
        return operator + " " + field
            + (value != null ? " " + value : "")
            + (value2 != null ? " .. " + value2 : "");
    }
}
