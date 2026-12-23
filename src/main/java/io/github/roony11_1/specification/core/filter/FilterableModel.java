package io.github.roony11_1.specification.core.filter;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Clase de config por modelo para declarar que campos son filtrables.
 * <p>
 * <b>Opcional</b>; complementa la fuente primaria {@link Filterable}
 * (estrategia hibrida). Si un modelo esta presente (la entidad implementa
 * esta interfaz o se pasa explicitamente), <b>manda</b> (override) en
 * {@link FilterPolicy#STRICT}: {@link #filterableFields()} define el conjunto
 * filtrable; {@code @Filterable} no amplia un modelo presente.
 * <b>Default-deny</b>: nada filtrable salvo lo declarado.
 * {@link NotFilterable} gana siempre, tambien sobre el modelo. En
 * {@link FilterPolicy#OPEN} todos los campos legibles son filtrables salvo
 * {@link NotFilterable}. La semantica exacta de presencia/merge se resuelve en
 * {@code FilterableFields}.
 * <p>
 * Interface pura; sin Spring; sin nueva dependencia. Los {@code Set}/
 * {@code Map} devueltos son copias: no se puede modificar el modelo a
 * traves de ellos; {@link #filterableFields()} y {@link #aliases()} son
 * inmutables; {@link #allowedOperators(String)} devuelve una copia nueva en
 * cada llamada.
 */
public interface FilterableModel
{
    /**
     * Campos filtrables; nombres internos + rutas nested explicitas.
     * Conjunto vacio = <b>nada filtrable</b>. Inmutable.
     */
    Set<String> filterableFields();

    /**
     * Operadores permitidos sobre {@code field}. Vacio = todos los operadores
     * (no solo los aplicables al tipo; la aplicabilidad se sigue validando
     * aguas abajo). Por defecto, sin restringir: {@link EnumSet#allOf}.
     */
    default Set<FilterOperator> allowedOperators(String field)
    {
        return EnumSet.allOf(FilterOperator.class);
    }

    /**
     * Alias external -&gt; internal. Se unen a {@code @Filterable(externalName)};
     * un alias no abre un campo no declarado. Por defecto, vacio.
     */
    default Map<String, String> aliases()
    {
        return Map.of();
    }

    /**
     * Modelo sin nada filtrable. No es {@code null};
     * {@link #filterableFields()} vacio.
     */
    static FilterableModel none()
    {
        return of();
    }

    /**
     * Allowlist simple: solo {@code fields} son filtrables (operadores todos;
     * sin alias; sin rutas nested implicitas). {@code fields == null} o
     * vacio =&gt; nada filtrable. Copia defensiva inmutable; duplicados y
     * elementos {@code null} se ignoran.
     */
    static FilterableModel of(String... fields)
    {
        Set<String> filterableFields = new LinkedHashSet<>();

        if (fields != null)
        {
            for (String field : fields)
            {
                if (field != null)
                    filterableFields.add(field);
            }
        }

        Set<String> immutableFields = Collections.unmodifiableSet(filterableFields);

        return new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return immutableFields;
            }
        };
    }
}
