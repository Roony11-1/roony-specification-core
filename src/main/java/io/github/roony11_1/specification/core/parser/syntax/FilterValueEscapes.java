package io.github.roony11_1.specification.core.parser.syntax;

import java.util.ArrayList;
import java.util.List;

/**
 * Utilidades de escape para valores que contienen el separador {@code |}.
 * <p>
 * Un pipe escapado con barra invertida ({@code \|}) forma parte del valor y no
 * actua como separador. Para escribir una barra invertida literal se usa
 * {@code \\}.
 */
final class FilterValueEscapes
{
    private FilterValueEscapes()
    {
    }

    static boolean hasUnescapedPipe(String rawValue)
    {
        if (rawValue == null)
            return false;

        for (int i = 0; i < rawValue.length(); i++)
        {
            char current = rawValue.charAt(i);

            if (current == '\\' && i + 1 < rawValue.length())
            {
                i++;
                continue;
            }

            if (current == '|')
                return true;
        }

        return false;
    }

    static List<String> splitUnescaped(String rawValue)    {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (int i = 0; i < rawValue.length(); i++)
        {
            char character = rawValue.charAt(i);

            if (character == '\\' && i + 1 < rawValue.length())
            {
                char next = rawValue.charAt(i + 1);

                if (next == '|' || next == '\\')
                {
                    current.append(next);
                    i++;
                    continue;
                }
            }

            if (character == '|')
            {
                parts.add(current.toString());
                current.setLength(0);
                continue;
            }

            current.append(character);
        }

        parts.add(current.toString());
        return parts;
    }

    static String unescape(String rawValue)
    {
        if (rawValue == null)
            return null;

        StringBuilder result = new StringBuilder(rawValue.length());

        for (int i = 0; i < rawValue.length(); i++)
        {
            char character = rawValue.charAt(i);

            if (character == '\\' && i + 1 < rawValue.length())
            {
                char next = rawValue.charAt(i + 1);

                if (next == '|' || next == '\\')
                {
                    result.append(next);
                    i++;
                    continue;
                }
            }

            result.append(character);
        }

        return result.toString();
    }
}
