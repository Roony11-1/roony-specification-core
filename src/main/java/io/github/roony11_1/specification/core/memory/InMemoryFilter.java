package io.github.roony11_1.specification.core.memory;

import java.util.ArrayList;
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
import io.github.roony11_1.specification.core.internal.FieldAccess;

/**
 * Ejecutor de referencia que aplica {@link FilterConditions} sobre una lista en
 * memoria.
 * <p>
 * Es util para pruebas, prototipos y ejemplos; no sustituye a un adaptador de
 * persistencia. Las condiciones se combinan con {@code AND}, los elementos
 * {@code null} se ignoran y el resultado es una lista inmutable que conserva el
 * orden original.
 * <p>
 * Los campos se leen por nombre mediante {@link FieldAccess} (componentes de
 * record, getters {@code getX()} / {@code isX()} o campos declarados, con la
 * misma resolucion que usa {@code FilterableFields}). Se admiten rutas
 * anidadas con puntos ({@code direccion.ciudad}). Los valores se convierten
 * al tipo declarado del campo mediante un {@link IValueConverter}
 * ({@link IValueConverter#convertValue(Class, Object)}), de modo que valores
 * ya tipados no pasan por una conversion textual.
 * <p>
 * <b>Semantica SQL 3VL</b> (logica trivalente, igual que los adaptadores JPA
 * y R2DBC): una condicion sobre un campo {@code null} (salvo {@code IS_NULL} /
 * {@code IS_NOT_NULL}) es <b>UNKNOWN</b>, no falsa; {@code NOT UNKNOWN =
 * UNKNOWN}; {@code UNKNOWN AND FALSE = FALSE}, {@code UNKNOWN OR TRUE =
 * TRUE}. Como en un {@code WHERE} de SQL, solo se conservan los elementos
 * cuyo resultado es <b>TRUE</b>. Asi, la misma {@link FilterExpression}
 * selecciona las mismas filas en memoria que en base de datos. Para incluir
 * filas con {@code null} tras una negacion hay que escribirlo explicitamente
 * (p. ej. {@code cond OR cond IS NULL}).
 */
public final class InMemoryFilter
{
    private final IValueConverter converter;

    private final ClassValue<Map<String, FieldAccess>> readers = new ClassValue<>()
    {
        @Override
        protected Map<String, FieldAccess> computeValue(Class<?> type)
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
     * Igual que {@link #filter(List, List)}, pero aplicando
     * <b>defensa en profundidad</b>: cada {@link FilterCondition} se valida contra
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
     * short-circuit. {@code filterableFields == null} =&gt; sin re-aplicar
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
            if (item != null && evaluate(item, expression) == Tri.TRUE)
                result.add(item);
        }

        return List.copyOf(result);
    }

    private boolean matches(Object item, List<FilterCondition> conditions)
    {
        // AND plano con semantica 3VL: solo TRUE conserva el elemento
        Tri result = Tri.TRUE;

        for (FilterCondition condition : conditions)
        {
            Tri current = evaluate(item, condition);

            if (current == Tri.FALSE)
                return false;

            if (current == Tri.UNKNOWN)
                result = Tri.UNKNOWN;
        }

        return result == Tri.TRUE;
    }

    /**
     * Evalua una {@link FilterExpression} con logica trivalente SQL (3VL):
     * {@code And([])=TRUE}, {@code Or([])=FALSE}, {@code Not(UNKNOWN) =
     * UNKNOWN}. AND/OR aplican las tablas de Kleene (con atajo cuando el
     * resultado ya esta decidido: {@code FALSE} en AND, {@code TRUE} en OR).
     */
    private Tri evaluate(Object item, FilterExpression expression)
    {
        return switch (expression)
        {
            case FilterExpression.Condition condition -> evaluate(item, condition.condition());
            case FilterExpression.And and ->
            {
                Tri result = Tri.TRUE;

                for (FilterExpression child : and.children())
                {
                    Tri current = evaluate(item, child);

                    if (current == Tri.FALSE)
                        yield Tri.FALSE;

                    if (current == Tri.UNKNOWN)
                        result = Tri.UNKNOWN;
                }

                yield result;
            }
            case FilterExpression.Or or ->
            {
                Tri result = Tri.FALSE;

                for (FilterExpression child : or.children())
                {
                    Tri current = evaluate(item, child);

                    if (current == Tri.TRUE)
                        yield Tri.TRUE;

                    if (current == Tri.UNKNOWN)
                        result = Tri.UNKNOWN;
                }

                yield result;
            }
            case FilterExpression.Not not -> evaluate(item, not.child()).not();
        };
    }

    private Tri evaluate(Object item, FilterCondition condition)
    {
        Located located = readPath(item, condition.getField());
        Object actual = located.value();
        FilterOperator operator = condition.getOperator();
        String field = condition.getField();

        if (operator == FilterOperator.IS_NULL)
            return Tri.of(actual == null);

        if (operator == FilterOperator.IS_NOT_NULL)
            return Tri.of(actual != null);

        if (actual == null)
            return Tri.UNKNOWN;

        Class<?> type = located.declaredType() != null
            ? located.declaredType()
            : actual.getClass();

        boolean result = switch (operator)
        {
            case EQ -> Objects.equals(actual, convertValue(type, condition.getValue(), field));
            case NE -> !Objects.equals(actual, convertValue(type, condition.getValue(), field));
            case LIKE -> contains(actual, condition.getValue(), false);
            case ILIKE -> contains(actual, condition.getValue(), true);
            case GT -> compare(actual, convertValue(type, condition.getValue(), field), field) > 0;
            case GTE -> compare(actual, convertValue(type, condition.getValue(), field), field) >= 0;
            case LT -> compare(actual, convertValue(type, condition.getValue(), field), field) < 0;
            case LTE -> compare(actual, convertValue(type, condition.getValue(), field), field) <= 0;
            case IN -> in(actual, type, condition.getValue(), field);
            case BETWEEN -> between(actual, type, condition.getValue(), condition.getValue2(), field);
            default -> throw new FilterException(
                FilterErrorCode.INVALID_OPERATOR, field,
                "Operador no soportado en memoria: " + operator);
        };

        return Tri.of(result);
    }

    private Object convertValue(Class<?> type, Object raw, String field)
    {
        if (raw == null)
            return null;

        try
        {
            return converter.convertValue(type, raw);
        }
        catch (FilterException e)
        {
            throw new FilterException(e.getCode(), field, e.getDetail(), e);
        }
    }

    private List<Object> convertListValues(Class<?> type, Object raw, String field)
    {
        try
        {
            return converter.convertList(type, raw);
        }
        catch (FilterException e)
        {
            throw new FilterException(e.getCode(), field, e.getDetail(), e);
        }
    }

    private boolean in(Object actual, Class<?> type, Object raw, String field)
    {
        return convertListValues(type, raw, field).contains(actual);
    }

    private boolean between(Object actual, Class<?> type, Object min, Object max, String field)
    {
        Object lower = convertValue(type, min, field);
        Object upper = convertValue(type, max, field);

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

    private Located readPath(Object item, String field)
    {
        Object current = item;
        Class<?> declaredType = null;

        for (String part : field.split("\\."))
        {
            if (current == null)
                return new Located(null, declaredType);

            FieldAccess access = reader(current.getClass(), part);
            declaredType = access.type();
            current = access.read(current);
        }

        return new Located(current, declaredType);
    }

    private FieldAccess reader(Class<?> type, String field)
    {
        return readers.get(type).computeIfAbsent(field, name -> FieldAccess.resolve(type, name)
            .orElseThrow(() -> new FilterException(
                FilterErrorCode.INVALID_FIELD, field,
                "No se encontro el campo '" + field + "' en " + type.getName())));
    }

    /** Valor leido en una ruta y el tipo declarado de su ultimo segmento. */
    private record Located(Object value, Class<?> declaredType)
    {
    }

    /** Logica trivalente SQL: un campo {@code null} produce {@code UNKNOWN}. */
    private enum Tri
    {
        TRUE,
        FALSE,
        UNKNOWN;

        static Tri of(boolean value)
        {
            return value ? TRUE : FALSE;
        }

        Tri not()
        {
            return switch (this)
            {
                case TRUE -> FALSE;
                case FALSE -> TRUE;
                case UNKNOWN -> UNKNOWN;
            };
        }
    }
}
