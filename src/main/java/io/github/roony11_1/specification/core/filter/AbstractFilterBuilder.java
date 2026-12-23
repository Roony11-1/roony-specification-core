package io.github.roony11_1.specification.core.filter;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public abstract class AbstractFilterBuilder<SELF extends AbstractFilterBuilder<SELF>>
{
    private final FilterConditions conditions;
    private FilterExpression expression;
    private FilterableFields filterableFields;

    protected AbstractFilterBuilder()
    {
        this.conditions = new FilterConditions();
    }

    protected AbstractFilterBuilder(FilterConditions conditions)
    {
        this.conditions = new FilterConditions();

        if (conditions != null)
            this.conditions.addAll(conditions.getConditions());
    }

    protected AbstractFilterBuilder(List<FilterCondition> conditions)
    {
        this.conditions = new FilterConditions();

        if (conditions != null)
            this.conditions.addAll(conditions);
    }

    protected abstract SELF self();

    protected final FilterConditions conditions()
    {
        return conditions;
    }

    protected final FilterExpression expression()
    {
        return expression;
    }

    protected final void setExpression(FilterExpression expression)
    {
        this.expression = expression;
    }

    public SELF withCondition(FilterCondition condition)
    {
        conditions.add(condition);

        return self();
    }

    public SELF withConditions(List<FilterCondition> conditions)
    {
        if (conditions != null)
            this.conditions.addAll(conditions);

        return self();
    }

    public SELF withConditions(FilterConditions conditions)
    {
        if (conditions != null)
            this.conditions.addAll(conditions.getConditions());

        return self();
    }

    public SELF withExpression(FilterExpression expression)
    {
        if (expression != null)
            this.expression = expression;

        return self();
    }

    /**
     * Allowlist opcional ({@code default-deny}): si esta presente, cada
     * adaptador debe validar la expresion efectiva antes de construir
     * (ver {@link #validateEffectiveExpression()}). Es la misma
     * configuracion para JPA, R2DBC y cualquier adaptador futuro.
     * Tipico: {@code withFilterable(FilterableFields.of(Producto.class))}.
     * {@code null} limpia la allowlist (sin validacion), en linea con el
     * resto de entradas opcionales tolerantes del builder.
     */
    public SELF withFilterable(FilterableFields fields)
    {
        this.filterableFields = fields;
        return self();
    }

    /**
     * Allowlist a partir de las anotaciones {@link Filterable} del modelo:
     * equivalente a {@code withFilterable(FilterableFields.of(entityType))}.
     * Es la firma unica en core (JPA, Spring, R2DBC y futuros adaptadores).
     *
     * @throws NullPointerException si {@code entityType} es {@code null}
     */
    public SELF withFilterable(Class<?> entityType)
    {
        Objects.requireNonNull(entityType, "entityType must not be null");
        return withFilterable(FilterableFields.of(entityType));
    }

    /**
     * Allowlist a partir de un {@link FilterableModel} explicito (gana sobre
     * las anotaciones del modelo), mas las anotaciones del tipo anidado.
     *
     * @throws NullPointerException si {@code entityType} es {@code null}
     */
    public SELF withFilterable(Class<?> entityType, FilterableModel model)
    {
        Objects.requireNonNull(entityType, "entityType must not be null");
        return withFilterable(FilterableFields.of(entityType, model));
    }

    protected final FilterableFields filterableFields()
    {
        return filterableFields;
    }

    /**
     * Expresion que realmente va a construir el adaptador: las condiciones
     * planas en {@code AND} con la expresion seteada (si hay ambas).
     */
    public final FilterExpression effectiveExpression()
    {
        return resolveEffectiveExpression();
    }

    /**
     * Valida la expresion efectiva contra la allowlist, si hay una
     * configurada. Los adaptadores deben llamarlo al inicio de su build.
     */
    protected final void validateEffectiveExpression()
    {
        if (filterableFields != null)
            filterableFields.validateExpression(resolveEffectiveExpression());
    }

    /**
     * Capa de alto nivel: agrega directamente al builder una condicion
     * {@code campo = valor}, sin construir el {@link FilterCondition} a mano.
     * Las validaciones (campo, valor, aridad) son las mismas que en
     * {@link FilterCondition}; con allowlist se valida al construir.
     */
    public SELF equalTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).equalTo(value));
    }

    /** Agrega {@code campo <> valor}. */
    public SELF notEqualTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).notEqualTo(value));
    }

    /** Agrega {@code campo > valor}. */
    public SELF greaterThan(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).greaterThan(value));
    }

    /** Agrega {@code campo >= valor}. */
    public SELF greaterThanOrEqualTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).greaterThanOrEqualTo(value));
    }

    /** Agrega {@code campo < valor}. */
    public SELF lessThan(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).lessThan(value));
    }

    /** Agrega {@code campo <= valor}. */
    public SELF lessThanOrEqualTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).lessThanOrEqualTo(value));
    }

    /** Agrega {@code campo BETWEEN min AND max}. */
    public SELF between(String field, Object min, Object max)
    {
        return withCondition(FilterCondition.where(field).between(min, max));
    }

    /** Agrega {@code campo IN (valores)}. */
    public SELF in(String field, Collection<?> values)
    {
        return withCondition(FilterCondition.where(field).in(values));
    }

    /** Agrega {@code campo IN (valores)} a partir de varargs. */
    public SELF in(String field, Object... values)
    {
        return withCondition(new FilterCondition(field, FilterOperator.IN,
            values == null ? null : java.util.Arrays.asList(values)));
    }

    /** Agrega {@code campo IS NULL}. */
    public SELF isNull(String field)
    {
        return withCondition(FilterCondition.where(field).isNull());
    }

    /** Agrega {@code campo IS NOT NULL}. */
    public SELF isNotNull(String field)
    {
        return withCondition(FilterCondition.where(field).isNotNull());
    }

    /** Agrega {@code campo LIKE '%valor%'} (sensible a mayusculas). */
    public SELF like(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).like(value));
    }

    /** Agrega {@code campo ILIKE '%valor%'} (sin distinguir mayusculas). */
    public SELF iLike(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).iLike(value));
    }

    public <T> SELF withWhen(
        T value,
        Predicate<T> predicate,
        Function<T, FilterCondition> conditionMapper)
    {
        Objects.requireNonNull(predicate, "predicate must not be null");
        Objects.requireNonNull(conditionMapper, "conditionMapper must not be null");

        if (value == null || !predicate.test(value))
            return self();

        conditions.add(conditionMapper.apply(value));
        return self();
    }

    /**
     * Variante de alto nivel: si {@code value} cumple el predicado aplica la
     * accion sobre el propio builder (por ejemplo
     * {@code (b, v) -> b.iLike("nombre", v)}), sin construir condiciones a mano.
     */
    public <T> SELF withWhen(
        T value,
        Predicate<T> predicate,
        BiConsumer<SELF, ? super T> action)
    {
        Objects.requireNonNull(predicate, "predicate must not be null");
        Objects.requireNonNull(action, "action must not be null");

        if (value != null && predicate.test(value))
            action.accept(self(), value);

        return self();
    }

    /**
     * Variante compacta de alto nivel: si {@code value} no es {@code null}
     * (y no es un {@link String} en blanco) ejecuta la accion sobre el propio
     * builder recibiendo el valor, sin repetir un predicado trivial. Por
     * ejemplo {@code .withWhen(nombre, (b, v) -> b.iLike("nombre", v))}.
     * Los valores booleanos o numericos falsy ({@code false}, {@code 0}) se
     * consideran presentes.
     */
    public <T> SELF withWhen(T value, BiConsumer<SELF, ? super T> action)
    {
        Objects.requireNonNull(action, "action must not be null");

        if (value == null || (value instanceof String text && text.isBlank()))
            return self();

        action.accept(self(), value);
        return self();
    }

    public SELF withWhen(boolean enabled, Supplier<FilterCondition> conditionSupplier)
    {
        Objects.requireNonNull(conditionSupplier, "conditionSupplier must not be null");

        if (!enabled)
            return self();
        conditions.add(conditionSupplier.get());
        return self();
    }

    /**
     * Variante de alto nivel sin valor: si {@code enabled} es true ejecuta la
     * accion sobre el propio builder (por ejemplo
     * {@code b -> b.between("precio", min, max)}).
     */
    public SELF withWhen(boolean enabled, Consumer<SELF> action)
    {
        Objects.requireNonNull(action, "action must not be null");

        if (enabled)
            action.accept(self());

        return self();
    }

    public SELF withGroup(Consumer<FilterConditions> groupConfigurer)
    {
        Objects.requireNonNull(groupConfigurer, "groupConfigurer must not be null");
        FilterConditions group = new FilterConditions();
        groupConfigurer.accept(group);

        if (!group.isEmpty())
            conditions.addAll(group.getConditions());
        
        return self();
    }

    protected final FilterExpression resolveEffectiveExpression()
    {
        FilterExpression conditionsExpression = conditions.toExpression();

        if (expression == null)
            return conditionsExpression;

        if (conditions.isEmpty())
            return expression;

        return FilterExpression.and(conditionsExpression, expression);
    }
}
