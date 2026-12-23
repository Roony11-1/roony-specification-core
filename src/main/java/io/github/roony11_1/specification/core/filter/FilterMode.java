package io.github.roony11_1.specification.core.filter;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declara la politica de filtrado por defecto de un modelo (normalmente la
 * entidad asociada al repositorio).
 * <p>
 * Precedencia de resolucion:
 * <ol>
 *   <li>override explicito del builder: {@code builder.policy(FilterPolicy)};</li>
 *   <li>esta anotacion en el tipo del modelo;</li>
 *   <li>propiedad global configurada (por ejemplo
 *       {@code roony.specification.filter-policy} en Spring Boot);</li>
 *   <li>{@link FilterPolicy#STRICT} por defecto en el builder.</li>
 * </ol>
 * En cualquier politica, {@link NotFilterable} gana siempre sobre
 * {@link Filterable}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface FilterMode
{
    /** Politica a aplicar al modelo. Por defecto {@link FilterPolicy#STRICT}. */
    FilterPolicy value() default FilterPolicy.STRICT;
}
