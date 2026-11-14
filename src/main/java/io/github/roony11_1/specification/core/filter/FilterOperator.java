package io.github.roony11_1.specification.core.filter;

import java.util.Locale;
import java.util.Optional;

/**
 * Operadores de filtrado y su aridad.
 * <p>
 * La aridad es la unica fuente de verdad: el parser y los adaptadores no
 * necesitan conocer casos especiales por operador.
 */
public enum FilterOperator
{
    EQ(1),
    NE(1),
    LIKE(1),
    ILIKE(1),
    GT(1),
    GTE(1),
    LT(1),
    LTE(1),
    IN(1),
    BETWEEN(2),
    IS_NULL(0),
    IS_NOT_NULL(0);

    private final int valueCount;

    FilterOperator(int valueCount)
    {
        this.valueCount = valueCount;
    }

    /**
     * Cantidad de valores que consume el operador.
     */
    public int valueCount()
    {
        return valueCount;
    }

    public boolean isUnary()
    {
        return valueCount == 0;
    }

    public boolean isBinary()
    {
        return valueCount == 2;
    }

    /**
     * Resuelve un operador a partir del token recibido en la sintaxis de filtros.
     * Acepta mayusculas y minusculas y el alias historico {@code neq} para {@link #NE}.
     */
    public static Optional<FilterOperator> fromToken(String token)
    {
        if (token == null)
            return Optional.empty();

        String normalized = token.trim().toUpperCase(Locale.ROOT);

        if (normalized.isEmpty())
            return Optional.empty();

        for (FilterOperator operator : values())
        {
            if (operator.name().equals(normalized))
                return Optional.of(operator);
        }

        return switch (normalized)
        {
            case "NEQ" -> Optional.of(NE);
            case "EQUALS" -> Optional.of(EQ);
            default -> Optional.empty();
        };
    }
}
