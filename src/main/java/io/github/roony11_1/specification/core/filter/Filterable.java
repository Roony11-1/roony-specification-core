package io.github.roony11_1.specification.core.filter;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca un campo de un modelo como filtrable en la politica
 * {@link FilterPolicy#STRICT} (default-deny).
 * <p>
 * <b>Gana {@link NotFilterable}:</b> si un miembro lleva ambas anotaciones,
 * {@code @NotFilterable} prevalece en cualquier politica y el campo se rechaza.
 * Nombre mal escrito o desconocido no abre el campo.
 * <p>
 * Se puede colocar sobre campos ({@code FIELD}), getters ({@code METHOD}) y
 * componentes de record ({@code RECORD_COMPONENT}). No aplica a campos
 * {@code static} ni {@code transient} ni a miembros sinteticos. No es
 * {@code @Inherited}; el escaneo de jerarquia lo resuelve el scanner.
 * <p>
 * No confundir con Hibernate {@code @Filter}/{@code @FilterDef} (inyecta
 * {@code WHERE} en SQL; no es seguridad; core no depende de Hibernate).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.FIELD, ElementType.METHOD, ElementType.RECORD_COMPONENT })
public @interface Filterable
{
    /**
     * Operadores permitidos sobre este campo. Vacio = todos los operadores
     * (la aplicabilidad al tipo se sigue validando aguas abajo).
     */
    FilterOperator[] operators() default {};

    /**
     * Nombre externo/alias publico aceptado en la entrada. Vacio = nombre
     * del campo. Un alias no abre un campo no declarado.
     */
    String externalName() default "";

    /**
     * Permite rutas anidadas {@code a.b} sobre el tipo anidado de este
     * campo (si el campo anidado es filtrable). No implica que {@code a.b}
     * sea filtrable por si solo.
     */
    boolean nested() default false;
}
