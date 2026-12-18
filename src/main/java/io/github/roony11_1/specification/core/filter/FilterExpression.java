package io.github.roony11_1.specification.core.filter;

import java.util.List;
import java.util.Objects;

/**
 * Arbol de combinacion logica sobre {@link FilterCondition}.
 * <p>
 * Una expresion es una hoja {@link Condition} o una combinacion logica:
 * <ul>
 *   <li>{@link And} — <b>AND</b>: todas las hijas deben coincidir;</li>
 *   <li>{@link Or} — <b>OR</b>: al menos una hija debe coincidir;</li>
 *   <li>{@link Not} — <b>NOT</b>: niega una subexpresion.</li>
 * </ul>
 * Con {@code AND} + {@code OR} + {@code NOT} se pueden construir
 * proposiciones (logica proposicional) sobre cualquier conjunto de
 * {@link FilterCondition}. No hay {@code XOR}: se expresa como
 * {@code (a AND NOT b) OR (NOT a AND b)}.
 * <p>
 * <b>Semantica:</b> logica trivalente SQL (3VL), igual que
 * {@code InMemoryFilter} y que los adaptadores JPA/R2DBC. Una condicion
 * sobre un campo ausente/{@code null} es <b>UNKNOWN</b> (salvo
 * {@code IS_NULL} / {@code IS_NOT_NULL}, que son TRUE/FALSE);
 * {@code NOT UNKNOWN = UNKNOWN}; {@code UNKNOWN AND FALSE = FALSE},
 * {@code UNKNOWN OR TRUE = TRUE}. Como en un {@code WHERE} de SQL, solo
 * se conserva lo que es <b>TRUE</b>: asi, la misma expresion selecciona
 * las mismas filas en memoria que en base de datos. Una
 * {@link And} vacia es <b>verdadera</b>; una {@link Or} vacia es
 * <b>falsa</b>; {@code NOT} sobre una expresion vacia niega ese valor.
 * Para incluir filas con {@code null} tras una negacion hay que escribirlo
 * explicitamente (p. ej. {@code cond OR cond IS NULL}).
 * <p>
 * <b>Allowlist:</b> la combinacion logica <b>no abre</b> campos ni operadores;
 * {@code FilterableFields.validateExpression(FilterExpression)} recorre el arbol y
 * valida cada hoja ({@link FilterCondition}) con las mismas reglas
 * default-deny que {@code FilterableFields.validate(FilterCondition)}.
 * <p>
 * Tipo <b>nuevo y aditivo</b>; no modifica {@link FilterOperator},
 * {@link FilterCondition} ni {@link FilterConditions}. Un
 * {@link FilterConditions} es equivalente a una {@link And} de sus hojas
 * ({@link FilterConditions#toExpression()}). Inmutable; sin dependencias.
 */
public sealed interface FilterExpression
    permits FilterExpression.Condition, FilterExpression.And, FilterExpression.Or, FilterExpression.Not
{
    // ---------------- factories ----------------

    /**
     * Hoja: una {@link FilterCondition}.
     *
     * @throws NullPointerException si {@code condition} es {@code null}
     */
    static FilterExpression condition(FilterCondition condition)
    {
        return new Condition(condition);
    }

    /**
     * Atajo para {@link #condition(FilterCondition)}.
     */
    static FilterExpression of(FilterCondition condition)
    {
        return condition(condition);
    }

    /**
     * {@code AND} de las hijas. Sin hijas => verdadero.
     *
     * @throws NullPointerException si {@code children} o algun elemento es {@code null}
     */
    static FilterExpression and(FilterExpression... children)
    {
        return new And(List.of(children == null ? new FilterExpression[0] : children));
    }

    /**
     * {@code AND} de las hijas. Sin hijas => verdadero.
     *
     * @throws NullPointerException si {@code children} o algun elemento es {@code null}
     */
    static FilterExpression and(List<FilterExpression> children)
    {
        return new And(children);
    }

    /**
     * {@code OR} de las hijas. Sin hijas => falso.
     *
     * @throws NullPointerException si {@code children} o algun elemento es {@code null}
     */
    static FilterExpression or(FilterExpression... children)
    {
        return new Or(List.of(children == null ? new FilterExpression[0] : children));
    }

    /**
     * {@code OR} de las hijas. Sin hijas => falso.
     *
     * @throws NullPointerException si {@code children} o algun elemento es {@code null}
     */
    static FilterExpression or(List<FilterExpression> children)
    {
        return new Or(children);
    }

    /**
     * {@code NOT} de una subexpresion.
     *
     * @throws NullPointerException si {@code child} es {@code null}
     */
    static FilterExpression not(FilterExpression child)
    {
        return new Not(child);
    }

    // ---------------- variantes ----------------

    /** Hoja {@link FilterCondition}. */
    record Condition(FilterCondition condition) implements FilterExpression
    {
        public Condition
        {
            Objects.requireNonNull(condition, "condition must not be null");
        }
    }

    /** <b>AND</b>. {@code And([])} es verdadero. Hijas inmutables, sin {@code null}. */
    record And(List<FilterExpression> children) implements FilterExpression
    {
        public And
        {
            children = immutableChildren(children);
        }
    }

    /** <b>OR</b>. {@code Or([])} es falso. Hijas inmutables, sin {@code null}. */
    record Or(List<FilterExpression> children) implements FilterExpression
    {
        public Or
        {
            children = immutableChildren(children);
        }
    }

    /** <b>NOT</b>. */
    record Not(FilterExpression child) implements FilterExpression
    {
        public Not
        {
            Objects.requireNonNull(child, "child must not be null");
        }
    }

    private static List<FilterExpression> immutableChildren(List<FilterExpression> children)
    {
        Objects.requireNonNull(children, "children must not be null");

        return List.copyOf(children); // rechaza elementos null
    }
}
