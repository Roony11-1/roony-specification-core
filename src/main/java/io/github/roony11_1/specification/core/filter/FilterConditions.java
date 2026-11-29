package io.github.roony11_1.specification.core.filter;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Coleccion mutable de {@link FilterCondition}.
 * <p>
 * Se comporta como un builder: {@link #add(FilterCondition)} y
 * {@link #addAll(List)} devuelven la misma instancia para permitir encadenar.
 * {@link #getConditions()} siempre devuelve una copia inmutable, de modo que
 * el llamador no puede modificar la coleccion ni observar cambios posteriores.
 * <p>
 * <b>Combinacion logica:</b> un {@code FilterConditions} siempre es una
 * <b>AND</b> de sus condiciones. Para <b>OR</b> / <b>NOT</b> o agrupaciones,
 * construir un {@link FilterExpression} ({@link #toExpression()}).
 */
public final class FilterConditions implements Iterable<FilterCondition>
{
    private final List<FilterCondition> conditions;

    public FilterConditions()
    {
        this.conditions = new ArrayList<>();
    }

    public FilterConditions(List<FilterCondition> conditions)
    {
        this();

        if (conditions != null)
            conditions.forEach(this::add);
    }

    public static FilterConditions of(FilterCondition... conditions)
    {
        FilterConditions result = new FilterConditions();

        if (conditions != null)
        {
            for (FilterCondition condition : conditions)
                result.add(condition);
        }

        return result;
    }

    public static FilterConditions copyOf(List<FilterCondition> conditions)
    {
        return new FilterConditions(conditions);
    }

    public FilterConditions add(FilterCondition condition)
    {
        conditions.add(requireCondition(condition));
        return this;
    }

    public FilterConditions addAll(List<FilterCondition> conditions)
    {
        if (conditions != null)
            conditions.forEach(this::add);

        return this;
    }

    private static FilterCondition requireCondition(FilterCondition condition)
    {
        return Objects.requireNonNull(condition, "condition must not be null");
    }

    public List<FilterCondition> getConditions()
    {
        return List.copyOf(conditions);
    }

    public boolean isEmpty()
    {
        return conditions.isEmpty();
    }

    public int size()
    {
        return conditions.size();
    }

    public Stream<FilterCondition> stream()
    {
        return getConditions().stream();
    }

    /**
     * Equivalente como {@link FilterExpression}: una <b>AND</b>
     * ({@link FilterExpression.And}) de todas las condiciones. Una lista
     * vacia equivale a una {@code And} vacia (verdadera). Aditivo; no cambia
     * {@link #getConditions()}.
     */
    public FilterExpression toExpression()
    {
        return FilterExpression.and(
            conditions.stream().map(FilterExpression::condition).toList());
    }

    @Override
    public Iterator<FilterCondition> iterator()
    {
        return getConditions().iterator();
    }

    @Override
    public boolean equals(Object o)
    {
        return this == o
            || (o instanceof FilterConditions that && conditions.equals(that.conditions));
    }

    @Override
    public int hashCode()
    {
        return conditions.hashCode();
    }

    @Override
    public String toString()
    {
        return "FilterConditions" + conditions;
    }
}
