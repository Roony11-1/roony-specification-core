package io.github.roony11_1.specification.core.filter;

import java.util.Collection;

public final class FilterField implements IFilterField
{
    private final String field;

    public FilterField(String field)
    {
        this.field = FilterCondition.requireField(field);
    }

    @Override
    public FilterCondition equalTo(Object value) 
    {
        return new FilterCondition(field, FilterOperator.EQ, value);
    }

    @Override
    public FilterCondition notEqualTo(Object value)
    {
        return new FilterCondition(field, FilterOperator.NE, value);
    }

    @Override
    public FilterCondition greaterThan(Object value) 
    {
        return new FilterCondition(field, FilterOperator.GT, value);
    }

    @Override
    public FilterCondition greaterThanOrEqualTo(Object value) 
    {
        return new FilterCondition(field, FilterOperator.GTE, value);
    }

    @Override
    public FilterCondition lessThan(Object value) 
    {
        return new FilterCondition(field, FilterOperator.LT, value);
    }

    @Override
    public FilterCondition lessThanOrEqualTo(Object value) 
    {
        return new FilterCondition(field, FilterOperator.LTE, value);
    }

    @Override
    public FilterCondition between(Object min, Object max) 
    {
        return new FilterCondition(field, FilterOperator.BETWEEN, min, max);
    }

    @Override
    public FilterCondition in(Collection<?> values) 
    {
        return new FilterCondition(field, FilterOperator.IN, values);
    }

    @Override
    public FilterCondition isNull() 
    {
        return new FilterCondition(field, FilterOperator.IS_NULL, null);
    }

    @Override
    public FilterCondition isNotNull() 
    {
        return new FilterCondition(field, FilterOperator.IS_NOT_NULL, null);
    }

    @Override
    public FilterCondition like(Object value)
    {
        return new FilterCondition(field, FilterOperator.LIKE, value);
    }

    @Override
    public FilterCondition iLike(Object value)
    {
        return new FilterCondition(field, FilterOperator.ILIKE, value);
    }
}
