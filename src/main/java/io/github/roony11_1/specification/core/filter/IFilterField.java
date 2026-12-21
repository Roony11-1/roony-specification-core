package io.github.roony11_1.specification.core.filter;

import java.util.Collection;

public interface IFilterField
{
    FilterCondition equalTo(Object value);
    FilterCondition notEqualTo(Object value);
    FilterCondition greaterThan(Object value);
    FilterCondition greaterThanOrEqualTo(Object value);
    FilterCondition lessThan(Object value);
    FilterCondition lessThanOrEqualTo(Object value);
    FilterCondition between(Object min, Object max);
    FilterCondition in(Collection<?> values);
    FilterCondition isNull();
    FilterCondition isNotNull();
    FilterCondition like(Object value);
    FilterCondition iLike(Object value);
}