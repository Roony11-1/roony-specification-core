package io.github.roony11_1.specification.core.parser;

import java.util.Optional;

import io.github.roony11_1.specification.core.filter.FilterCondition;

/**
 * Contrato de interpretacion de la sintaxis de filtros.
 * <p>
 * Una implementacion convierte el valor crudo recibido para un campo en una
 * {@link FilterCondition}. Devuelve {@link Optional#empty()} cuando el valor
 * no representa un filtro (por ejemplo, {@code null} o cadena vacia).
 */
public interface IFilterParser
{
    Optional<FilterCondition> parse(String field, String rawValue);
}
