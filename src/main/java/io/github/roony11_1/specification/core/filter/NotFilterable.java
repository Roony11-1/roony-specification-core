package io.github.roony11_1.specification.core.filter;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Excluye explicitamente un miembro del modelo de los campos filtrables.
 * <p>
 * <b>Gana siempre</b> en ambas politicas ({@link FilterPolicy#STRICT} y
 * {@link FilterPolicy#OPEN}), incluso si el mismo miembro tambien esta
 * anotado con {@link Filterable}. En ese caso el campo se rechaza con
 * {@code FilterException} {@code INVALID_FIELD} al validar el filtro.
 * <p>
 * Aplica a campos ({@code FIELD}), getters ({@code METHOD}) y componentes de
 * record ({@code RECORD_COMPONENT}).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.RECORD_COMPONENT })
public @interface NotFilterable
{
}
