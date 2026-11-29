package io.github.roony11_1.specification.core.memory;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import io.github.roony11_1.specification.core.converter.DefaultValueConverter;
import io.github.roony11_1.specification.core.converter.IValueConverter;
import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.core.filter.FilterableFields;

/**
 * Ejecutor de referencia que aplica {@link FilterConditions} sobre una lista en
 * memoria.
 * <p>
 * Es util para pruebas, prototipos y ejemplos; no sustituye a un adaptador de
 * persistencia. Las condiciones se combinan con {@code AND}, los elementos
 * {@code null} se ignoran y el resultado es una lista inmutable que conserva el
 * orden original.
 * <p>
 * Los campos se leen por nombre: componentes de record, getters
 * ({@code getX()} / {@code isX()}) o campos declarados. Se admiten rutas
 * anidadas con puntos ({@code direccion.ciudad}). Los valores se convierten al
 * tipo real del campo mediante un {@link IValueConverter}.
 */
public final class InMemoryFilter
{
    private final IValueConverter converter;

    private final ClassValue<Map<String, FieldReader>> readers = new ClassValue<>()
    {
        @Override
        protected Map<String, FieldReader> computeValue(Class<?> type)
        {
            return new ConcurrentHashMap<>();
        }
    };

    public InMemoryFilter()
    {
        this(new DefaultValueConverter());
    }

    public InMemoryFilter(IValueConverter converter)
    {
        this.converter = Objects.requireNonNull(converter, "converter must not be null");
    }

    public <T> List<T> filter(List<T> items, FilterConditions conditions)
    {
        Objects.requireNonNull(conditions, "conditions must not be null");

        return filter(items, conditions.getConditions());
    }

    /**
     * Igual que {@link #filter(List, FilterConditions)}, pero aplicando
     * <b>defensa en profundidad</b>: cada {@link FilterCondition} se valida
     * contra {@code filterableFields} ({@link FilterableFields#validate},
     * <b>default-deny</b>) ademas del check actual de campo inexistente
     * ({@code INVALID_FIELD}); operador no permitido {@code INVALID_OPERATOR}.
     * {@code filterableFields == null} =&gt; comportamiento actual. Aditivo;
     * <b>no es control de acceso BD</b>.
     */
    public <T> List<T> filter(List<T> items, FilterConditions conditions, FilterableFields filterableFields)
    {
        Objects.requireNonNull(conditions, "conditions must not be null");

        return filter(items, conditions.getConditions(), filterableFields);
    }

    public <T> List<T> filter(List<T> items, List<FilterCondition> conditions)
    {
        return filter(items, conditions, null);
    }

    /**
     * Igual que {@link #filter(List, List)}, pero con una
     * {@link FilterExpression} (<b>AND</b>/<b>OR</b>/<b>NOT</b>, agrupacion).
     * La combinacion logica <b>no abre</b> campos ni operadores. Una
     * {@link FilterExpression.And} vacia devuelve todos los elementos no
     * nulos; una {@link FilterExpression.Or} vacia, ninguno.
     */
    public <T> List<T> filter(List<T> items, FilterExpression expression)
    {
        return filter(items, expression, null);
    }

    /**
     * Igual que {@link #filter(List, FilterExpression)}, con <b>defensa en
     * profundidad</b>: {@code filterableFields} (si no es {@code null})
     * re-aplica {@link FilterableFields#validateExpression(FilterExpression)}
     * (<b>default-deny</b>; {@code INVALID_FIELD}/{@code INVALID_OPERATOR})
     * sobre <b>cada hoja</b> antes de evaluar; no se valida por
     * short-circuit. {@code filterableFields == null} => sin re-aplicar
     * allowlist. <b>No es control de acceso BD.</b>
     */
    public <T> List<T> filter(List<T> items, FilterExpression expression, FilterableFields filterableFields)
    {
        Objects.requireNonNull(items, "items must not be null");
        Objects.requireNonNull(expression, "expression must not be null");

        // validacion completa del arbol ANTES de evaluar (no depende de short-circuit)
        if (filterableFields != null)
            filterableFields.validateExpression(expression);

        List<T> result = new ArrayList<>();

        for (T item : items)
        {
            if (item != null && matches(item, expression))
                result.add(item);
        }

        return List.copyOf(result);
    }

    /**
     * Igual que {@link #filter(List, List)}, pero aplicando <b>defensa en
     * profundidad</b>: cada {@link FilterCondition} se valida contra
     * {@code filterableFields} ({@link FilterableFields#validate},
     * <b>default-deny</b>) ademas del check actual de campo inexistente
     * ({@code INVALID_FIELD}); operador no permitido {@code INVALID_OPERATOR}.
     * {@code filterableFields == null} =&gt; comportamiento actual. Aditivo;
     * <b>no es control de acceso BD</b>.
     */
    public <T> List<T> filter(List<T> items, List<FilterCondition> conditions, FilterableFields filterableFields)
    {
        Objects.requireNonNull(items, "items must not be null");
        Objects.requireNonNull(conditions, "conditions must not be null");

        for (FilterCondition condition : conditions)
        {
            if (condition == null)
                throw new FilterException("La condicion no puede ser nula");
        }

        // defensa en profundidad (aditivo; sin FilterableFields => comportamiento actual)
        if (filterableFields != null)
        {
            for (FilterCondition condition : conditions)
                filterableFields.validate(condition);
        }

        if (conditions.isEmpty())
            return items.stream().filter(Objects::nonNull).toList();

        List<T> result = new ArrayList<>();

        for (T item : items)
        {
            if (item != null && matches(item, conditions))
                result.add(item);
        }

        return List.copyOf(result);
    }

    private boolean matches(Object item, List<FilterCondition> conditions)
    {
        for (FilterCondition condition : conditions)
        {
            if (!matches(item, condition))
                return false;
        }

        return true;
    }

    /**
     * Evalua una {@link FilterExpression} con logica binaria (2VL), igual que
     * las condiciones individuales. {@code And([])=true}, {@code
     * Or([])=false}. Short-circuit en AND/OR.
     */
    private boolean matches(Object item, FilterExpression expression)
    {
        return switch (expression)
        {
            case FilterExpression.Condition condition -> matches(item, condition.condition());
            case FilterExpression.And and ->
            {
                for (FilterExpression child : and.children())
                {
                    if (!matches(item, child))
                        yield false;
                }

                yield true;
            }
            case FilterExpression.Or or ->
            {
                for (FilterExpression child : or.children())
                {
                    if (matches(item, child))
                        yield true;
                }

                yield false;
            }
            case FilterExpression.Not not -> !matches(item, not.child());
        };
    }

    private boolean matches(Object item, FilterCondition condition)
    {
        Object actual = readPath(item, condition.getField());
        FilterOperator operator = condition.getOperator();

        if (operator == FilterOperator.IS_NULL)
            return actual == null;

        if (operator == FilterOperator.IS_NOT_NULL)
            return actual != null;

        if (actual == null)
            return false;

        Class<?> type = actual.getClass();
        String field = condition.getField();

        return switch (operator)
        {
            case EQ -> Objects.equals(actual, convert(type, condition.getValue(), field));
            case NE -> !Objects.equals(actual, convert(type, condition.getValue(), field));
            case LIKE -> contains(actual, condition.getValue(), false);
            case ILIKE -> contains(actual, condition.getValue(), true);
            case GT -> compare(actual, convert(type, condition.getValue(), field), field) > 0;
            case GTE -> compare(actual, convert(type, condition.getValue(), field), field) >= 0;
            case LT -> compare(actual, convert(type, condition.getValue(), field), field) < 0;
            case LTE -> compare(actual, convert(type, condition.getValue(), field), field) <= 0;
            case IN -> in(actual, type, condition.getValue(), field);
            case BETWEEN -> between(actual, type, condition.getValue(), condition.getValue2(), field);
            default -> throw new FilterException(
                FilterErrorCode.INVALID_OPERATOR, field,
                "Operador no soportado en memoria: " + operator);
        };
    }

    private Object convert(Class<?> type, Object raw, String field)
    {
        if (raw == null)
            return null;

        try
        {
            return converter.convert(type, String.valueOf(raw));
        }
        catch (FilterException e)
        {
            throw new FilterException(e.getCode(), field, e.getDetail(), e);
        }
    }

    private boolean in(Object actual, Class<?> type, Object raw, String field)
    {
        List<Object> values;

        if (raw instanceof Collection<?> collection)
        {
            values = new ArrayList<>(collection.size());

            for (Object value : collection)
                values.add(convert(type, value, field));
        }
        else
        {
            try
            {
                values = converter.convertList(type, raw == null ? null : String.valueOf(raw));
            }
            catch (FilterException e)
            {
                throw new FilterException(e.getCode(), field, e.getDetail(), e);
            }
        }

        return values.contains(actual);
    }

    private boolean between(Object actual, Class<?> type, Object min, Object max, String field)
    {
        Object lower = convert(type, min, field);
        Object upper = convert(type, max, field);

        return compare(actual, lower, field) >= 0
            && compare(actual, upper, field) <= 0;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int compare(Object actual, Object expected, String field)
    {
        if (!(actual instanceof Comparable comparable))
            throw new FilterException(
                FilterErrorCode.UNSUPPORTED_TYPE, field,
                "El campo no es comparable: " + actual.getClass().getName());

        if (expected == null)
            throw new FilterException(
                FilterErrorCode.MISSING_VALUE, field,
                "El valor de comparacion no puede ser nulo");

        try
        {
            return comparable.compareTo(expected);
        }
        catch (ClassCastException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_VALUE, field,
                "No se puede comparar " + actual.getClass().getName()
                    + " con " + expected.getClass().getName(), e);
        }
    }

    private static boolean contains(Object actual, Object expected, boolean ignoreCase)
    {
        if (expected == null)
            return false;

        String value = String.valueOf(actual);
        String target = String.valueOf(expected);

        if (ignoreCase)
        {
            value = value.toLowerCase(Locale.ROOT);
            target = target.toLowerCase(Locale.ROOT);
        }

        return value.contains(target);
    }

    private Object readPath(Object item, String field)
    {
        Object current = item;

        for (String part : field.split("\\."))
        {
            if (current == null)
                return null;

            current = reader(current.getClass(), part).read(current);
        }

        return current;
    }

    private FieldReader reader(Class<?> type, String field)
    {
        return readers.get(type).computeIfAbsent(field, name -> resolveReader(type, name));
    }

    private static FieldReader resolveReader(Class<?> type, String field)
    {
        if (type.isRecord())
        {
            for (RecordComponent component : type.getRecordComponents())
            {
                if (component.getName().equals(field))
                {
                    Method accessor = component.getAccessor();
                    accessor.setAccessible(true);

                    return target -> invoke(accessor, target, field);
                }
            }
        }

        Method getter = findGetter(type, field);

        if (getter != null)
        {
            getter.setAccessible(true);

            return target -> invoke(getter, target, field);
        }

        Field declared = findField(type, field);

        if (declared != null)
        {
            declared.setAccessible(true);

            return target -> readField(declared, target, field);
        }

        throw new FilterException(
            FilterErrorCode.INVALID_FIELD, field,
            "No se encontro el campo '" + field + "' en " + type.getName());
    }

    private static Method findGetter(Class<?> type, String field)
    {
        if (field.isEmpty())
            return null;

        String suffix = Character.toUpperCase(field.charAt(0)) + field.substring(1);

        for (String name : List.of("get" + suffix, "is" + suffix))
        {
            try
            {
                Method method = type.getMethod(name);

                if (method.getParameterCount() == 0 && method.getReturnType() != void.class)
                    return method;
            }
            catch (NoSuchMethodException ignored)
            {
                // Se prueba el siguiente candidato.
            }
        }

        return null;
    }

    private static Field findField(Class<?> type, String field)
    {
        Class<?> current = type;

        while (current != null && current != Object.class)
        {
            try
            {
                return current.getDeclaredField(field);
            }
            catch (NoSuchFieldException ignored)
            {
                current = current.getSuperclass();
            }
        }

        return null;
    }

    private static Object readField(Field field, Object target, String name)
    {
        try
        {
            return field.get(target);
        }
        catch (IllegalAccessException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, name,
                "No se puede acceder al campo '" + name + "'", e);
        }
    }

    private static Object invoke(Method method, Object target, String field)
    {
        try
        {
            return method.invoke(target);
        }
        catch (IllegalAccessException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, field,
                "No se puede acceder al campo '" + field + "'", e);
        }
        catch (InvocationTargetException e)
        {
            Throwable cause = e.getCause() != null ? e.getCause() : e;

            throw new FilterException(
                FilterErrorCode.INVALID_VALUE, field,
                "Error leyendo el campo '" + field + "': " + cause.getMessage(), cause);
        }
    }

    @FunctionalInterface
    private interface FieldReader
    {
        Object read(Object target);
    }
}
