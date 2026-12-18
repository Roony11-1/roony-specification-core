package io.github.roony11_1.specification.core.filter;

import java.lang.reflect.Array;
import java.util.Collection;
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
        this.value = value;
        this.value2 = value2;
    }

    private static String requireField(String field)
    {
        if (field == null || field.isBlank())
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, field,
                "El campo del filtro no puede ser nulo o vacio");

        return field;
    }

    private static FilterOperator requireOperator(FilterOperator operator)
    {
        if (operator == null)
            throw new FilterException(
                FilterErrorCode.INVALID_OPERATOR, null,
                "El operador del filtro no puede ser nulo");

        return operator;
    }

    private static void validateArity(FilterOperator operator, Object value, Object value2, String field)
    {
        int expected = operator.valueCount();

        if (expected == 0 && (value != null || value2 != null))
            throw new FilterException(
                FilterErrorCode.INVALID_ARITY, field,
                "El operador " + operator + " no admite valores");

        if (expected >= 1 && isBlank(value))
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, field,
                "El operador " + operator + " requiere un valor");

        if (expected == 1 && value2 != null)
            throw new FilterException(
                FilterErrorCode.INVALID_ARITY, field,
                "El operador " + operator + " solo admite un valor");

        if (expected == 2 && isBlank(value2))
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, field,
                "El operador " + operator + " requiere dos valores");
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

    @Override
    public boolean equals(Object o)
    {
        if (this == o)
            return true;

        if (!(o instanceof FilterCondition that))
            return false;

        return Objects.equals(field, that.field)
            && operator == that.operator
            && Objects.equals(value, that.value)
            && Objects.equals(value2, that.value2);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(field, operator, value, value2);
    }

    @Override
    public String toString()
    {
        return operator + " " + field
            + (value != null ? " " + value : "")
            + (value2 != null ? " .. " + value2 : "");
    }
}
