package io.github.roony11_1.specification.core.parser;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.parser.syntax.BetweenSyntax;
import io.github.roony11_1.specification.core.parser.syntax.EqualitySyntax;
import io.github.roony11_1.specification.core.parser.syntax.IFilterSyntax;
import io.github.roony11_1.specification.core.parser.syntax.InSyntax;
import io.github.roony11_1.specification.core.parser.syntax.PipeSyntax;

/**
 * Parser por defecto: aplica la primera {@link IFilterSyntax} que acepte el
 * valor.
 * <p>
 * Las reglas se reciben por constructor, asi que se pueden sustituir o
 * ampliar sin tocar esta clase.
 */
public final class DefaultFilterParser implements IFilterParser
{
    private final List<IFilterSyntax> syntaxes;

    public DefaultFilterParser()
    {
        this(defaultSyntaxes());
    }

    public DefaultFilterParser(List<IFilterSyntax> syntaxes)
    {
        Objects.requireNonNull(syntaxes, "syntaxes must not be null");

        if (syntaxes.isEmpty())
            throw new FilterException(
                FilterErrorCode.INVALID_OPERATOR, "La lista de sintaxis no puede estar vacía");

        this.syntaxes = List.copyOf(syntaxes);
    }

    public static DefaultFilterParser withDefaults()
    {
        return new DefaultFilterParser();
    }

    public static List<IFilterSyntax> defaultSyntaxes()
    {
        return List.of(
            new PipeSyntax(),
            new InSyntax(),
            new BetweenSyntax(),
            new EqualitySyntax());
    }

    @Override
    public Optional<FilterCondition> parse(String field, String rawValue)
    {
        if (rawValue == null || rawValue.isEmpty())
            return Optional.empty();

        for (IFilterSyntax syntax : syntaxes)
        {
            if (syntax.supports(rawValue))
                return Optional.of(syntax.parse(field, rawValue));
        }

        throw new FilterException(
            FilterErrorCode.INVALID_OPERATOR, field,
            "No hay sintaxis registrada para el valor: " + rawValue);
    }
}
