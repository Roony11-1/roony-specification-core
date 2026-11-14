package io.github.roony11_1.specification.core.parser.syntax;

import io.github.roony11_1.specification.core.filter.FilterCondition;

/**
 * Una regla de sintaxis dentro de la cadena de parsing.
 * <p>
 * {@link DefaultFilterParser} consulta las reglas en orden y usa la primera que
 * acepte el valor. Añadir una sintaxis nueva consiste en implementar esta
 * interfaz y registrarla; no requiere modificar el parser.
 */
public interface IFilterSyntax
{
    boolean supports(String rawValue);

    FilterCondition parse(String field, String rawValue);
}
