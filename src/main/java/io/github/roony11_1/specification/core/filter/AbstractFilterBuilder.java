package io.github.roony11_1.specification.core.filter;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

public abstract class AbstractFilterBuilder<SELF extends AbstractFilterBuilder<SELF>>
{
    private final FilterConditions conditions;
    private FilterExpression expression;
    private FilterableFields explicitFilterableFields;
    private Class<?> filterEntityType;
    /**
     * Default de la politica directamente en el builder: {@link FilterPolicy#STRICT}.
     * Un override explicito ({@link #policy(FilterPolicy)}) o {@link FilterMode}
     * en el modelo tienen prioridad; este default puede ser sustituido por la
     * configuracion global del adaptador (por ejemplo Spring Boot) sin marcar
     * un override.
     */
    private FilterPolicy defaultFilterPolicy = FilterPolicy.STRICT;
    private FilterPolicy filterPolicyOverride;

    protected AbstractFilterBuilder()
    {
        this((FilterConditions) null, (Class<?>) null, FilterPolicy.STRICT);
    }

    protected AbstractFilterBuilder(FilterConditions conditions)
    {
        this(conditions, (Class<?>) null, FilterPolicy.STRICT);
    }

    protected AbstractFilterBuilder(List<FilterCondition> conditions)
    {
        this(conditions, (Class<?>) null, FilterPolicy.STRICT);
    }

    protected AbstractFilterBuilder(Class<?> entityType)
    {
        this((FilterConditions) null, entityType, FilterPolicy.STRICT);
    }

    protected AbstractFilterBuilder(FilterConditions conditions, Class<?> entityType)
    {
        this(conditions, entityType, FilterPolicy.STRICT);
    }

    protected AbstractFilterBuilder(List<FilterCondition> conditions, Class<?> entityType)
    {
        this(conditions, entityType, FilterPolicy.STRICT);
    }

    protected AbstractFilterBuilder(FilterPolicy defaultFilterPolicy)
    {
        this((FilterConditions) null, (Class<?>) null, defaultFilterPolicy);
    }

    protected AbstractFilterBuilder(Class<?> entityType, FilterPolicy defaultFilterPolicy)
    {
        this((FilterConditions) null, entityType, defaultFilterPolicy);
    }

    protected AbstractFilterBuilder(
        FilterConditions conditions, Class<?> entityType, FilterPolicy defaultFilterPolicy)
    {
        this.conditions = new FilterConditions();

        if (conditions != null)
            this.conditions.addAll(conditions.getConditions());

        this.filterEntityType = entityType;

        if (defaultFilterPolicy != null)
            this.defaultFilterPolicy = defaultFilterPolicy;
    }

    protected AbstractFilterBuilder(
        List<FilterCondition> conditions, Class<?> entityType, FilterPolicy defaultFilterPolicy)
    {
        this.conditions = new FilterConditions();

        if (conditions != null)
            this.conditions.addAll(conditions);

        this.filterEntityType = entityType;

        if (defaultFilterPolicy != null)
            this.defaultFilterPolicy = defaultFilterPolicy;
    }

    protected abstract SELF self();

    protected final FilterConditions conditions()
    {
        return conditions;
    }

    protected final FilterExpression expression()
    {
        return expression;
    }

    protected final void setExpression(FilterExpression expression)
    {
        this.expression = expression;
    }

    public SELF withCondition(FilterCondition condition)
    {
        conditions.add(condition);

        return self();
    }

    public SELF withConditions(List<FilterCondition> conditions)
    {
        if (conditions != null)
            this.conditions.addAll(conditions);

        return self();
    }

    public SELF withConditions(FilterConditions conditions)
    {
        if (conditions != null)
            this.conditions.addAll(conditions.getConditions());

        return self();
    }

    public SELF withExpression(FilterExpression expression)
    {
        if (expression != null)
            this.expression = expression;

        return self();
    }

    /**
     * Allowlist opcional explicita. Si esta presente, cada adaptador valida
     * la expresion efectiva antes de construir (ver
     * {@link #validateEffectiveExpression()}). La politica efectiva se
     * resuelve con {@link #effectiveFilterPolicy()}: override del builder
     * ({@link #policy(FilterPolicy)}) &gt; {@link FilterMode} del modelo &gt;
     * default configurado en el builder. {@code null} limpia la allowlist
     * (sin validacion), en linea con el resto de entradas opcionales
     * tolerantes del builder.
     */
    public SELF withFilterable(FilterableFields fields)
    {
        this.explicitFilterableFields = fields;

        if (fields == null)
            this.filterEntityType = null; // null limpia la allowlist tambien si vino por constructor

        return self();
    }

    /**
     * Atajo historico equivalente a configurar la allowlist a partir de las
     * anotaciones del modelo. La clase de entidad debe pasarse por el
     * constructor del builder; este metodo se conserva deprecado para
     * compatibilidad durante una minor (se eliminara en la siguiente).
     * Sigue funcionando igual que antes de la deprecacion.
     *
     * @throws NullPointerException si {@code entityType} es {@code null}
     * @deprecated pasar la clase de entidad al constructor del builder y usar
     *             {@link #policy(FilterPolicy)} para el override de politica
     */
    @Deprecated(forRemoval = true)
    public SELF withFilterable(Class<?> entityType)
    {
        Objects.requireNonNull(entityType, "entityType must not be null");
        this.filterEntityType = entityType;
        this.explicitFilterableFields = FilterableFields.of(entityType);
        return self();
    }

    /**
     * Allowlist a partir de un {@link FilterableModel} explicito (gana sobre
     * las anotaciones del modelo en {@link FilterPolicy#STRICT}), mas las
     * anotaciones del tipo anidado. Se conserva deprecado; la clase de entidad
     * va en el constructor del builder.
     *
     * @throws NullPointerException si {@code entityType} es {@code null}
     * @deprecated pasar la clase de entidad al constructor del builder
     */
    @Deprecated(forRemoval = true)
    public SELF withFilterable(Class<?> entityType, FilterableModel model)
    {
        Objects.requireNonNull(entityType, "entityType must not be null");
        this.filterEntityType = entityType;
        this.explicitFilterableFields = FilterableFields.of(entityType, model);
        return self();
    }

    /**
     * Override puntual de la politica de filtrado del builder. Si se llama,
     * gana sobre {@link FilterMode} del modelo, sobre la configuracion global
     * y sobre el default {@link FilterPolicy#STRICT}. {@code null} limpia el
     * override y vuelve a la resolucion normal.
     */
    public SELF policy(FilterPolicy policy)
    {
        this.filterPolicyOverride = policy;
        return self();
    }

    /**
     * Politica efectiva segun la precedencia: override del builder &gt;
     * {@link FilterMode} del modelo &gt; default configurado (global) &gt;
     * {@link FilterPolicy#STRICT} directo en el builder.
     */
    protected final FilterPolicy effectiveFilterPolicy()
    {
        if (filterPolicyOverride != null)
            return filterPolicyOverride;

        if (filterEntityType != null)
        {
            FilterPolicy fromModel = FilterableFields.policyFromAnnotation(filterEntityType);

            if (fromModel != null)
                return fromModel;
        }

        if (explicitFilterableFields != null
            && explicitFilterableFields.policy() != FilterPolicy.STRICT)
            return explicitFilterableFields.policy();

        return defaultFilterPolicy;
    }

    /**
     * {@link FilterableFields} efectivos tras aplicar la politica resuelta.
     * {@code null} si no hay allowlist configurada (ni por constructor ni
     * explicitamente).
     */
    protected final FilterableFields resolveFilterableFields()
    {
        FilterPolicy policy = effectiveFilterPolicy();

        if (explicitFilterableFields != null)
            return explicitFilterableFields.withPolicy(policy);

        if (filterEntityType != null)
            return FilterableFields.of(filterEntityType).withPolicy(policy);

        return null;
    }

    protected final FilterableFields filterableFields()
    {
        return resolveFilterableFields();
    }

    protected final Class<?> filterEntityType()
    {
        return filterEntityType;
    }

    /** Cambia el default de politica sin marcar un override explicito. */
    protected final void withDefaultFilterPolicy(FilterPolicy defaultFilterPolicy)
    {
        if (defaultFilterPolicy != null)
            this.defaultFilterPolicy = defaultFilterPolicy;
    }

    /**
     * Expresion que realmente va a construir el adaptador: las condiciones
     * planas en {@code AND} con la expresion seteada (si hay ambas).
     */
    public final FilterExpression effectiveExpression()
    {
        return resolveEffectiveExpression();
    }

    /**
     * Valida la expresion efectiva contra la allowlist efectiva (si hay una
     * configurada). Los adaptadores deben llamarlo al inicio de su build.
     */
    protected final void validateEffectiveExpression()
    {
        FilterableFields fields = resolveFilterableFields();

        if (fields != null)
            fields.validateExpression(resolveEffectiveExpression());
    }

    /**
     * Valida una expresion concreta contra la allowlist efectiva, si hay una
     * configurada. Util para adaptadores que reciben la expresion ya resuelta.
     */
    protected final void validateExpression(FilterExpression expression)
    {
        if (expression == null)
            return;

        FilterableFields fields = resolveFilterableFields();

        if (fields != null)
            fields.validateExpression(expression);
    }

    /**
     * Capa de alto nivel: agrega directamente al builder una condicion
     * {@code campo = valor}, sin construir el {@link FilterCondition} a mano.
     * Las validaciones (campo, valor, aridad) son las mismas que en
     * {@link FilterCondition}; con allowlist se valida al construir.
     */
    public SELF equalTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).equalTo(value));
    }

    /** Agrega {@code campo <> valor}. */
    public SELF notEqualTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).notEqualTo(value));
    }

    /** Agrega {@code campo > valor}. */
    public SELF greaterThan(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).greaterThan(value));
    }

    /** Agrega {@code campo >= valor}. */
    public SELF greaterThanOrEqualTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).greaterThanOrEqualTo(value));
    }

    /** Agrega {@code campo < valor}. */
    public SELF lessThan(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).lessThan(value));
    }

    /** Agrega {@code campo <= valor}. */
    public SELF lessThanOrEqualTo(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).lessThanOrEqualTo(value));
    }

    /** Agrega {@code campo BETWEEN min AND max}. */
    public SELF between(String field, Object min, Object max)
    {
        return withCondition(FilterCondition.where(field).between(min, max));
    }

    /** Agrega {@code campo IN (valores)}. */
    public SELF in(String field, Collection<?> values)
    {
        return withCondition(FilterCondition.where(field).in(values));
    }

    /** Agrega {@code campo IN (valores)} a partir de varargs. */
    public SELF in(String field, Object... values)
    {
        return withCondition(new FilterCondition(field, FilterOperator.IN,
            values == null ? null : java.util.Arrays.asList(values)));
    }

    /** Agrega {@code campo IS NULL}. */
    public SELF isNull(String field)
    {
        return withCondition(FilterCondition.where(field).isNull());
    }

    /** Agrega {@code campo IS NOT NULL}. */
    public SELF isNotNull(String field)
    {
        return withCondition(FilterCondition.where(field).isNotNull());
    }

    /** Agrega {@code campo LIKE '%valor%'} (sensible a mayusculas). */
    public SELF like(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).like(value));
    }

    /** Agrega {@code campo ILIKE '%valor%'} (sin distinguir mayusculas). */
    public SELF iLike(String field, Object value)
    {
        return withCondition(FilterCondition.where(field).iLike(value));
    }

    public <T> SELF withWhen(
        T value,
        Predicate<T> predicate,
        Function<T, FilterCondition> conditionMapper)
    {
        Objects.requireNonNull(predicate, "predicate must not be null");
        Objects.requireNonNull(conditionMapper, "conditionMapper must not be null");

        if (value == null || !predicate.test(value))
            return self();

        conditions.add(conditionMapper.apply(value));
        return self();
    }

    /**
     * Variante de alto nivel: si {@code value} cumple el predicado aplica la
     * accion sobre el propio builder (por ejemplo
     * {@code (b, v) -> b.iLike("nombre", v)}), sin construir condiciones a mano.
     */
    public <T> SELF withWhen(
        T value,
        Predicate<T> predicate,
        BiConsumer<SELF, ? super T> action)
    {
        Objects.requireNonNull(predicate, "predicate must not be null");
        Objects.requireNonNull(action, "action must not be null");

        if (value != null && predicate.test(value))
            action.accept(self(), value);

        return self();
    }

    /**
     * Variante compacta de alto nivel: si {@code value} no es {@code null}
     * (y no es un {@link String} en blanco) ejecuta la accion sobre el propio
     * builder recibiendo el valor, sin repetir un predicado trivial. Por
     * ejemplo {@code .withWhen(nombre, (b, v) -> b.iLike("nombre", v))}.
     * Los valores booleanos o numericos falsy ({@code false}, {@code 0}) se
     * consideran presentes.
     */
    public <T> SELF withWhen(T value, BiConsumer<SELF, ? super T> action)
    {
        Objects.requireNonNull(action, "action must not be null");

        if (value == null || (value instanceof String text && text.isBlank()))
            return self();

        action.accept(self(), value);
        return self();
    }

    public SELF withWhen(boolean enabled, Supplier<FilterCondition> conditionSupplier)
    {
        Objects.requireNonNull(conditionSupplier, "conditionSupplier must not be null");

        if (!enabled)
            return self();
        conditions.add(conditionSupplier.get());
        return self();
    }

    /**
     * Variante de alto nivel sin valor: si {@code enabled} es true ejecuta la
     * accion sobre el propio builder (por ejemplo
     * {@code b -> b.between("precio", min, max)}).
     */
    public SELF withWhen(boolean enabled, Consumer<SELF> action)
    {
        Objects.requireNonNull(action, "action must not be null");

        if (enabled)
            action.accept(self());

        return self();
    }

    public SELF withGroup(Consumer<FilterConditions> groupConfigurer)
    {
        Objects.requireNonNull(groupConfigurer, "groupConfigurer must not be null");
        FilterConditions group = new FilterConditions();
        groupConfigurer.accept(group);

        if (!group.isEmpty())
            conditions.addAll(group.getConditions());
        
        return self();
    }

    protected final FilterExpression resolveEffectiveExpression()
    {
        FilterExpression conditionsExpression = conditions.toExpression();

        if (expression == null)
            return conditionsExpression;

        if (conditions.isEmpty())
            return expression;

        return FilterExpression.and(conditionsExpression, expression);
    }
}
