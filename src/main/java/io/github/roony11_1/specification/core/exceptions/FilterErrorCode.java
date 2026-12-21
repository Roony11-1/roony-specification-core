package io.github.roony11_1.specification.core.exceptions;

/**
 * Clasificacion estable de los errores de filtrado.
 * <p>
 * Permite a los adaptadores HTTP traducir un fallo de filtro sin depender del
 * texto del mensaje.
 */
public enum FilterErrorCode
{
    /** El nombre del campo es nulo o vacio. */
    INVALID_FIELD,

    /** El operador no existe o no se reconoce. */
    INVALID_OPERATOR,

    /** Falta un valor requerido por el operador. */
    MISSING_VALUE,

    /** El valor no se puede interpretar con el tipo esperado. */
    INVALID_VALUE,

    /** El operador recibe una cantidad de valores distinta de la esperada. */
    INVALID_ARITY,

    /** La coleccion de valores de un filtro IN es invalida. */
    INVALID_COLLECTION,

    /** No hay un parser registrado para el tipo destino. */
    UNSUPPORTED_TYPE,

    /**
     * La forma de la expresion no tiene representacion en el destino
     * (p. ej. un {@code OR} vacio en un adaptador sin literal falso).
     * Distinto de {@link #UNSUPPORTED_TYPE}, que habla de tipos de valor.
     */
    UNSUPPORTED_EXPRESSION,

    /** La cadena de filtro no respeta la gramatica esperada. */
    INVALID_SYNTAX
}
