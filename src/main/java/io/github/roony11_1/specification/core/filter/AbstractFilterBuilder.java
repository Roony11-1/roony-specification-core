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
        if (!enabled)
            return self();

        Objects.requireNonNull(conditionSupplier, "conditionSupplier must not be null");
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
