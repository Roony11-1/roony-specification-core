package io.github.roony11_1.specification.core.filter;

import java.util.List;
import java.util.Objects;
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

    public SELF withWhen(boolean enabled, Supplier<FilterCondition> conditionSupplier)
    {
        Objects.requireNonNull(conditionSupplier, "conditionSupplier must not be null");

        if (!enabled)
            return self();
        conditions.add(conditionSupplier.get());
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
