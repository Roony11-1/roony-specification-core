package io.github.roony11_1.specification.core.filter;

/**
 * Politica de allowlist de campos filtrables aplicada al construir un filtro.
 * <p>
 * La politica por defecto es {@link #STRICT} y se resuelve en el builder
 * ({@code AbstractFilterBuilder}); el override explicito del builder
 * ({@code policy(FilterPolicy)}) gana sobre {@link FilterMode} en el modelo y
 * sobre la configuracion global.
 */
public enum FilterPolicy
{
    /**
     * Solo los campos declarados filtrables ({@code @Filterable} o
     * {@code FilterableModel}) son aceptados. Es el comportamiento
     * <b>default-deny</b> historico y el valor por defecto del builder.
     * {@link NotFilterable} siempre gana aunque el campo tenga
     * {@code @Filterable}.
     */
    STRICT,

    /**
     * Todos los campos legibles del modelo son filtrables salvo los marcados
     * con {@link NotFilterable}. {@code @NotFilterable} gana siempre, incluso
     * si el mismo campo tambien tiene {@code @Filterable}.
     */
    OPEN
}
