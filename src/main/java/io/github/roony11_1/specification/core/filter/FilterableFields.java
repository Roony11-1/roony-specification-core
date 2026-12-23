package io.github.roony11_1.specification.core.filter;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.internal.FieldAccess;

/**
 * Conjunto inmutable de campos filtrables de un modelo.
 * <p>
 * <b>Estrategia hibrida</b> (ver {@link Filterable} + {@link FilterableModel}):
 * <ul>
 *   <li>{@link Filterable} como <b>fuente primaria</b>: escaner por reflexion
 *       sobre {@code FIELD}/{@code METHOD}/{@code RECORD_COMPONENT}, records,
 *       getters {@code getX}/{@code isX}, <b>herencia</b> (superclases;
 *       interfaces si aplica); {@code transient} no filtrable; {@code static}
 *       no filtrable; miembros sinteticos ignorados; no se requiere
 *       {@code public} ({@code setAccessible} como {@code InMemoryFilter});
 *       {@code @Filterable} en campo no legible => <b>falla cerrado</b>.</li>
 *   <li>{@link FilterableModel} <b>opcional</b>: la entidad lo implementa, o se
 *       pasa explicitamente. Si hay modelo, <b>modelo presente => manda
 *       (override)</b>: {@link FilterableModel#filterableFields()} define el
 *       conjunto filtrable (+ rutas nested explicitas);
 *       {@link FilterableModel#none()} => nada filtrable; vacio => nada
 *       filtrable; {@code @Filterable} se sigue escaneando pero <b>no
 *       amplifica</b> un modelo presente. Modelo explicito gana sobre el
 *       implementado por la entidad.</li>
 * </ul>
 * <p>
 * <b>Politica ({@link FilterPolicy}):</b>
 * <ul>
 *   <li>{@link FilterPolicy#STRICT} (default): solo los campos con
 *       {@link Filterable} o declarados en {@link FilterableModel} son
 *       filtrables (<b>default-deny</b>).</li>
 *   <li>{@link FilterPolicy#OPEN}: todos los campos legibles del modelo son
 *       filtrables salvo los marcados con {@link NotFilterable}.</li>
 * </ul>
 * <p>
 * <b>{@link NotFilterable} gana siempre</b> en ambas politicas, incluso si el
 * mismo miembro tiene {@link Filterable}: el campo se rechaza con
 * {@code INVALID_FIELD} y no se abre por alias.
 * <p>
 * <b>Default-deny (STRICT):</b> sin {@code @Filterable} y sin
 * {@link FilterableModel}, nada es filtrable. Campo no declarado, nombre mal
 * escrito, conflicto de merge, tipo anidado no resoluble, reserva o ciclo =>
 * no filtrable / {@link FilterException}. No se enumera al cliente la
 * allowlist.
 * <p>
 * <b>Alias:</b> {@link Filterable#externalName()} + {@link
 * FilterableModel#aliases()} (external -> internal) se unen; se chequea
 * siempre el nombre interno tras alias; un alias <b>no abre</b> campo no
 * declarado; sin duplicar; conflicto alias<->campo interno => falla cerrado.
 * <p>
 * <b>Nested {@code a.b}:</b> {@code @Filterable} en {@code a} no implica
 * {@code a.b}. Se permite si ({@code nested=true} en {@code a} y {@code b}
 * filtrable en el tipo anidado) o <b>camino explicito</b> ({@code a.b} en
 * {@link FilterableModel#filterableFields()}). Operadores del <b>campo
 * hoja</b>. Tipo anidado no resoluble => falla cerrado. Proteccion contra
 * ciclos. Raiz {@code a} filtrable no implica {@code a.b}. La allowlist es
 * ortogonal a la persistencia (no es control de acceso BD).
 * <p>
 * <b>{@code page}/{@code size}/{@code sort}:</b> no son campos filtrables; no
 * se anotan; no se listan; un alias no los reabre.
 * <p>
 * Inmutable (copias defensivas). Sin Spring; sin nueva dependencia.
 */
public final class FilterableFields
{
    /**
     * Nombres reservados que nunca son campos filtrables (paginacion/orden);
     * no se anotan, no se listan, un alias no los reabre.
     */
    public static final Set<String> RESERVED_FIELDS = Set.of("page", "size", "sort");

    private static final Set<FilterOperator> ALL_OPERATORS =
        Collections.unmodifiableSet(EnumSet.allOf(FilterOperator.class));

    private static final Set<FilterOperator> NO_OPERATORS = Set.of();

    /**
     * Cache por tipo para {@link #of(Class)}: el escaneo por reflexion se
     * hace una sola vez por clase (la instancia es inmutable y segura para
     * compartir). {@code ClassValue} evita retener clases entre
     * classloaders. El overload con modelo explicito no se cachea, porque
     * la instancia del modelo puede variar entre llamadas.
     */
    private static final ClassValue<FilterableFields> CACHE_STRICT = new ClassValue<>()
    {
        @Override
        protected FilterableFields computeValue(Class<?> type)
        {
            FilterableModel implemented = modelFromEntity(type);
            return build(type, implemented, implemented != null, FilterPolicy.STRICT);
        }
    };

    private static final ClassValue<FilterableFields> CACHE_OPEN = new ClassValue<>()
    {
        @Override
        protected FilterableFields computeValue(Class<?> type)
        {
            FilterableModel implemented = modelFromEntity(type);
            return build(type, implemented, implemented != null, FilterPolicy.OPEN);
        }
    };

    private final Class<?> entity;
    private final FilterableModel model; // null si no hay modelo
    private final boolean modelPresent;
    private final FilterPolicy policy;
    private final Map<String, ScannedMember> scannedAnnotated; // @Filterable por nombre interno
    private final Set<String> filterableFields; // internos + rutas nested explicitas
    private final Map<String, String> aliases; // external -> internal
    private final Set<String> conflictedNames; // falla cerrado

    private FilterableFields(
        Class<?> entity,
        FilterableModel model,
        boolean modelPresent,
        FilterPolicy policy,
        Map<String, ScannedMember> scannedAnnotated,
        Set<String> filterableFields,
        Map<String, String> aliases,
        Set<String> conflictedNames)
    {
        this.entity = entity;
        this.model = model;
        this.modelPresent = modelPresent;
        this.policy = policy != null ? policy : FilterPolicy.STRICT;
        this.scannedAnnotated = Collections.unmodifiableMap(new LinkedHashMap<>(scannedAnnotated));
        this.filterableFields = Collections.unmodifiableSet(new LinkedHashSet<>(filterableFields));
        this.aliases = Collections.unmodifiableMap(new LinkedHashMap<>(aliases));
        this.conflictedNames = Collections.unmodifiableSet(new LinkedHashSet<>(conflictedNames));
    }

    // ---------------- factories ----------------

    /**
     * Escanea {@code entity}. Si {@code entity} tiene {@link FilterMode}, esa
     * es la politica; si no, {@link FilterPolicy#STRICT}. Si implementa
     * {@link FilterableModel}, ese modelo esta presente y manda en
     * {@link FilterPolicy#STRICT}.
     *
     * @throws NullPointerException si {@code entity} es {@code null}
     */
    public static FilterableFields of(Class<?> entity)
    {
        Objects.requireNonNull(entity, "entity must not be null");

        FilterPolicy annotated = policyFromAnnotation(entity);
        FilterPolicy policy = annotated != null ? annotated : FilterPolicy.STRICT;

        return policy == FilterPolicy.OPEN ? CACHE_OPEN.get(entity) : CACHE_STRICT.get(entity);
    }

    /**
     * Politica declarada con {@link FilterMode} en {@code entity} (o en su
     * jerarquia), o {@code null} si no hay anotacion.
     */
    public static FilterPolicy policyFromAnnotation(Class<?> entity)
    {
        if (entity == null)
            return null;

        for (Class<?> type : FieldAccess.hierarchy(entity))
        {
            FilterMode mode = type.getAnnotation(FilterMode.class);

            if (mode != null)
                return mode.value() != null ? mode.value() : FilterPolicy.STRICT;
        }

        return null;
    }

    /** Devuelve una vista equivalente con la politica indicada (cacheada en {@link #of(Class)}). */
    public FilterableFields withPolicy(FilterPolicy policy)
    {
        FilterPolicy normalized = policy != null ? policy : FilterPolicy.STRICT;

        if (normalized == this.policy)
            return this;

        return build(entity, model, modelPresent, normalized);
    }

    /** Politica con la que se construyo esta allowlist. */
    public FilterPolicy policy()
    {
        return policy;
    }

    /**
     * Si {@code entity} implementa {@link FilterableModel}, instancia sin
     * argumentos para leer el contrato. Si no se puede instanciar, <b>falla
     * cerrado</b>: modelo presente sin campos (nada filtrable).
     */
    private static FilterableModel modelFromEntity(Class<?> entity)
    {
        if (!FilterableModel.class.isAssignableFrom(entity))
            return null;

        try
        {
            java.lang.reflect.Constructor<?> constructor = entity.getDeclaredConstructor();
            constructor.setAccessible(true);
            return (FilterableModel) constructor.newInstance();
        }
        catch (ReflectiveOperationException | RuntimeException | LinkageError e)
        {
            // no instanciable => modelo presente vacio => nada filtrable
            return new FilterableModel()
            {
                @Override
                public Set<String> filterableFields()
                {
                    return Set.of();
                }
            };
        }
    }

    /**
     * Escanea {@code entity} con un modelo explicito. Si hay modelo explicito,
     * <b>gana sobre</b> el implementado por la entidad. {@code model == null}
     * => solo anotaciones (no se auto-detecta el modelo implementado por la
     * entidad en este overload).
     *
     * @throws NullPointerException si {@code entity} es {@code null}
     */
    public static FilterableFields of(Class<?> entity, FilterableModel model)
    {
        Objects.requireNonNull(entity, "entity must not be null");

        FilterPolicy annotated = policyFromAnnotation(entity);
        FilterPolicy policy = annotated != null ? annotated : FilterPolicy.STRICT;

        return build(entity, model, model != null, policy);
    }

    /**
     * Igual que {@link #of(Class, FilterableModel)} con politica explicita.
     *
     * @throws NullPointerException si {@code entity} es {@code null}
     */
    public static FilterableFields of(
        Class<?> entity, FilterableModel model, FilterPolicy policy)
    {
        Objects.requireNonNull(entity, "entity must not be null");

        FilterPolicy effective = policy != null ? policy : FilterPolicy.STRICT;

        return build(entity, model, model != null, effective);
    }

    // ---------------- API ----------------

    /**
     * {@code true} si {@code field} es filtrable. Resuelve alias; chequea
     * nombre interno; default-deny; nested {@code a.b}; reservados no;
     * conflictos no; tipo no resoluble no; proteccion contra ciclos.
     */
    public boolean isFilterable(String field)
    {
        return isFilterableInternal(field);
    }

    /**
     * Operadores permitidos sobre {@code field}. Resuelve alias. Vacio = nada
     * permitido (el campo no es filtrable); <b>conjunto completo = sin
     * restriccion extra</b>. Modelo gana sobre anotacion; operadores del
     * campo hoja en nested. Copia inmutable.
     */
    public Set<FilterOperator> allowedOperators(String field)
    {
        return allowedOperatorsInternal(field);
    }

    /**
     * Alias external -> internal. Incluye {@link Filterable#externalName()} +
     * {@link FilterableModel#aliases()}. Unido; sin duplicar; conflictos
     * fallan cerrado; reservados excluidos. Copia inmutable.
     */
    public Map<String, String> aliases()
    {
        return aliases;
    }

    /**
     * Campos filtrables: nombres internos + rutas nested explicitas. No
     * incluye {@code page}/{@code size}/{@code sort}. Copia inmutable.
     */
    public Set<String> filterableFields()
    {
        return filterableFields;
    }

    /**
     * Valida que {@code condition} sea filtrable: resuelve alias; chequea
     * nombre interno; operador permitido.
     *
     * @throws NullPointerException si {@code condition} es {@code null}
     * @throws FilterException {@link FilterErrorCode#INVALID_FIELD} si el
     *         campo no es filtrable; {@link FilterErrorCode#INVALID_OPERATOR}
     *         si el operador no esta permitido. Sin enumerar la allowlist.
     */
    public void validate(FilterCondition condition)
    {
        Objects.requireNonNull(condition, "condition must not be null");

        String internal = resolveInternalName(condition.getField());

        if (!isFilterable(internal))
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, internal, "Campo no filtrable");

        FilterOperator operator = condition.getOperator();

        if (operator == null || !allowedOperators(internal).contains(operator))
            throw new FilterException(
                FilterErrorCode.INVALID_OPERATOR, internal,
                "Operador no permitido para el campo");
    }

    /**
     * Valida una {@link FilterExpression} completa: recorre el arbol y aplica
     * {@link #validate(FilterCondition)} a <b>cada hoja</b> {@link
     * FilterExpression.Condition}. La combinacion logica (<b>AND</b>/<b>OR</b>/
     * <b>NOT</b>, agrupacion, vacios) <b>no abre</b> campos ni operadores;
     * las reglas default-deny / fail-closed son las mismas que para una sola
     * condicion. Sin enumerar la allowlist.
     *
     * @throws NullPointerException si {@code expression} es {@code null}
     * @throws FilterException {@link FilterErrorCode#INVALID_FIELD} si alguna
     *         hoja no es filtrable; {@link FilterErrorCode#INVALID_OPERATOR}
     *         si algun operador no esta permitido.
     */
    public void validateExpression(FilterExpression expression)
    {
        Objects.requireNonNull(expression, "expression must not be null");

        switch (expression)
        {
            case FilterExpression.Condition condition -> validate(condition.condition());
            case FilterExpression.And and -> and.children().forEach(this::validateExpression);
            case FilterExpression.Or or -> or.children().forEach(this::validateExpression);
            case FilterExpression.Not not -> validateExpression(not.child());
        }
    }

    /**
     * Resuelve alias external -> internal. Nombre desconocido => se devuelve
     * igual; <b>no abre</b> campo no declarado; no se aplica sobre nombres
     * reservados. {@code null} => {@code null}.
     */
    public String resolveAlias(String externalName)
    {
        if (externalName == null)
            return null;

        if (conflictedNames.contains(externalName))
            return externalName;

        if (aliases.containsKey(externalName))
            return aliases.get(externalName);

        // alias en la raiz + ruta nested: external.a.b -> internal.a.b
        int dot = externalName.indexOf('.');

        if (dot > 0)
        {
            String root = externalName.substring(0, dot);

            if (conflictedNames.contains(root))
                return externalName;

            if (aliases.containsKey(root))
                return aliases.get(root) + externalName.substring(dot);
        }

        return externalName;
    }

    /**
     * {@link FilterableFields} del tipo anidado de {@code field} (para
     * {@code a.b}); vacio si no resoluble o reservado. Opcional.
     */
    public Optional<FilterableFields> nested(String field)
    {
        if (field == null || field.isBlank())
            return Optional.empty();

        String key = resolveInternalName(field);

        if (key == null || key.isBlank() || RESERVED_FIELDS.contains(key) || key.indexOf('.') >= 0)
            return Optional.empty();

        Class<?> nestedType = memberType(entity, key);

        if (nestedType == null)
            return Optional.empty();

        try
        {
            return Optional.of(FilterableFields.of(nestedType));
        }
        catch (RuntimeException e)
        {
            return Optional.empty(); // tipo no resoluble => falla cerrado
        }
    }

    /** @return si hay {@link FilterableModel} presente. */
    public boolean isModelPresent()
    {
        return modelPresent;
    }

    /** @return nombre del tipo escaneado. */
    public String entityType()
    {
        return entity.getName();
    }

    // ---------------- internals ----------------

    private boolean isFilterableInternal(String field)
    {
        if (field == null)
            return false;

        if (field.isBlank())
            return false;

        String key = resolveInternalName(field);

        if (key == null || key.isBlank())
            return false;

        if (RESERVED_FIELDS.contains(key))
            return false;

        if (conflictedNames.contains(key))
            return false;

        if (filterableFields.contains(key))
            return !key.contains(".") || resolvablePath(entity, key);

        return nestedOpen(key);
    }

    /**
     * {@code a.b}: raiz filtrable + nested=true + resto filtrable en el tipo
     * anidado; el resto se acorta en cada paso => termina; proteccion contra
     * ciclos en {@link #resolvablePath}.
     */
    private boolean nestedOpen(String key)
    {
        int dot = key.indexOf('.');

        if (dot < 0)
            return false;

        String root = key.substring(0, dot);
        String sub = key.substring(dot + 1);

        if (root.isBlank() || sub.isBlank() || RESERVED_FIELDS.contains(root))
            return false;

        if (!filterableFields.contains(root) || !nestedFlag(root))
            return false;

        Class<?> rootType = memberType(entity, root);

        if (rootType == null)
            return false;

        // el resto es mas corto que key => recursion finita (ciclo de tipo no
        // genera recursion infinita; el camino explicito se valida aparte)
        return nestedFields(rootType, policy).isFilterable(sub);
    }

    private Set<FilterOperator> allowedOperatorsInternal(String field)
    {
        if (field == null || field.isBlank())
            return NO_OPERATORS;

        String key = resolveInternalName(field);

        if (key == null || key.isBlank() || RESERVED_FIELDS.contains(key) || conflictedNames.contains(key))
            return NO_OPERATORS;

        if (!isFilterableInternal(key))
            return NO_OPERATORS;

        return allowedOperatorsFor(key);
    }

    /**
     * Operadores del campo hoja; asume {@code key} ya validado como filtrable.
     * Modelo presente => manda si restringe; anotacion en hoja; vacio = todos.
     */
    private Set<FilterOperator> allowedOperatorsFor(String key)
    {
        key = resolveInternalName(key);

        // modelo presente => manda si restringe explicitamente (solo STRICT);
        // en OPEN todos los campos legibles son filtrables salvo @NotFilterable
        if (modelPresent && policy == FilterPolicy.STRICT)
        {
            Set<FilterOperator> fromModel = safeModelAllowedOperators(key);

            if (restrictive(fromModel))
                return immutableCopy(fromModel);
        }

        int dot = key.indexOf('.');

        if (dot >= 0)
        {
            String root = key.substring(0, dot);
            String sub = key.substring(dot + 1);
            Class<?> rootType = memberType(entity, root);

            if (rootType == null)
                return NO_OPERATORS;

            // el resto es mas corto que key => recursion finita; hoja ya validada
            return nestedFields(rootType, policy).allowedOperatorsFor(sub);
        }

        // anotacion en el campo hoja (fusionada); vacio = todos
        ScannedMember member = scannedAnnotated.get(key);

        if (member != null && member.operators != null && !member.operators.isEmpty())
            return immutableCopy(member.operators);

        return immutableCopy(ALL_OPERATORS);
    }

    private boolean restrictive(Set<FilterOperator> operators)
    {
        if (operators == null || operators.isEmpty())
            return false;

        Set<FilterOperator> cleaned = cleanOperators(operators);

        return !cleaned.isEmpty() && !cleaned.containsAll(ALL_OPERATORS);
    }

    private Set<FilterOperator> safeModelAllowedOperators(String field)
    {
        try
        {
            return model.allowedOperators(field);
        }
        catch (RuntimeException e)
        {
            return null; // no restringir extra / falla cerrado a anotacion
        }
    }

    // ---------------- construction ----------------

    private static FilterableFields build(
        Class<?> entity, FilterableModel model, boolean modelPresent, FilterPolicy policy)
    {
        FilterPolicy effectivePolicy = policy != null ? policy : FilterPolicy.STRICT;

        // 1. escaneo @Filterable / @NotFilterable
        Map<String, ScannedMember> scanned = scanAnnotated(entity);

        // 2. conflictos + reservados + no legible => no se abre
        Set<String> conflicted = new LinkedHashSet<>();

        for (ScannedMember member : scanned.values())
        {
            if (member.conflict)
                conflicted.add(member.name);
        }

        // 3. conjunto filtrable
        Set<String> filterable = new LinkedHashSet<>();
        Set<String> modelFields = modelPresent ? safeFilterableFields(model) : Set.of();

        if (effectivePolicy == FilterPolicy.OPEN)
        {
            // OPEN: todos los campos legibles salvo @NotFilterable
            filterable.addAll(scanOpenReadableNames(entity));
        }
        else if (!modelPresent)
        {
            for (ScannedMember member : scanned.values())
            {
                if (member.filterable)
                    filterable.add(member.name);
            }
        }
        else
        {
            for (String raw : modelFields)
            {
                if (raw == null || raw.isBlank())
                    continue;

                String name = raw.trim();

                if (RESERVED_FIELDS.contains(name) || conflicted.contains(name))
                    continue;

                if (blockedByNotFilterable(scanned, name))
                    continue;

                if (name.indexOf('.') >= 0)
                {
                    // camino explicito nested
                    if (resolvablePath(entity, name))
                        filterable.add(name);
                }
                else if (memberReadable(entity, name))
                {
                    filterable.add(name);
                }
                // no abrir campo inexistente / no legible
            }
        }

        // limpiar reservados/conflictos/@NotFilterable (gana siempre)
        filterable.removeAll(RESERVED_FIELDS);
        filterable.removeAll(conflicted);

        for (ScannedMember member : scanned.values())
        {
            if (!member.notFilterable)
                continue;

            String blocked = member.name;
            filterable.removeIf(name -> name.equals(blocked) || name.startsWith(blocked + "."));
        }

        // 4. aliases (union; conflicto => falla cerrado)
        Map<String, String> aliases = new LinkedHashMap<>();

        // 4a. @Filterable(externalName) sobre campos filtrables
        for (ScannedMember member : scanned.values())
        {
            if (!member.filterable || member.conflict)
                continue;

            if (!filterable.contains(member.name))
                continue; // alias no abre campo no declarado

            String external = member.externalName == null ? "" : member.externalName.trim();

            if (external.isEmpty() || external.equals(member.name))
                continue;

            addAlias(aliases, conflicted, filterable, external, member.name);
        }

        // 4b. FilterableModel.aliases()
        Map<String, String> modelAliases = modelPresent ? safeModelAliases(model) : Map.of();

        for (Map.Entry<String, String> entry : modelAliases.entrySet())
        {
            if (entry.getKey() == null || entry.getValue() == null)
                continue;

            String external = entry.getKey().trim();
            String internal = entry.getValue().trim();

            if (external.isEmpty() || internal.isEmpty())
                continue;

            addAlias(aliases, conflicted, filterable, external, internal);
        }

        // 5. conflictos: no abrir
        filterable.removeAll(conflicted);
        aliases.values().removeIf(internal -> conflicted.contains(internal));

        Set<String> immutableFilterable = Collections.unmodifiableSet(new LinkedHashSet<>(filterable));
        Map<String, String> immutableAliases = Collections.unmodifiableMap(new LinkedHashMap<>(aliases));

        return new FilterableFields(
            entity, model, modelPresent, effectivePolicy,
            scanned, immutableFilterable, immutableAliases,
            Collections.unmodifiableSet(new LinkedHashSet<>(conflicted)));
    }

    private static boolean blockedByNotFilterable(
        Map<String, ScannedMember> scanned, String name)
    {
        if (name == null)
            return false;

        ScannedMember exact = scanned.get(name);

        if (exact != null && exact.notFilterable)
            return true;

        int dot = name.indexOf('.');

        if (dot > 0)
        {
            ScannedMember root = scanned.get(name.substring(0, dot));

            if (root != null && root.notFilterable)
                return true;
        }

        return false;
    }

    private static void addAlias(
        Map<String, String> aliases, Set<String> conflicted,
        Set<String> filterable, String external, String internal)
    {
        if (RESERVED_FIELDS.contains(external) || RESERVED_FIELDS.contains(internal))
            return; // reservado no se reabre

        if (external.equals(internal))
            return;

        // conflicto alias <-> campo interno filtrable distinto
        if (filterable.contains(external) && !external.equals(internal))
        {
            conflicted.add(external);
            aliases.remove(external);
            return;
        }

        String existing = aliases.get(external);

        if (existing != null)
        {
            if (!existing.equals(internal))
            {
                conflicted.add(external); // dos alias distintos al mismo external
                aliases.remove(external);
            }
            return; // mismo external -> mismo internal: no duplicar
        }

        aliases.put(external, internal);
    }

    private static Set<String> safeFilterableFields(FilterableModel model)
    {
        Set<String> out = new LinkedHashSet<>();

        try
        {
            Set<String> fields = model.filterableFields();

            if (fields != null)
            {
                for (String field : fields)
                {
                    if (field != null)
                        out.add(field);
                }
            }
        }
        catch (RuntimeException e)
        {
            return Set.of(); // modelo roto => nada filtrable
        }

        return out;
    }

    private static Map<String, String> safeModelAliases(FilterableModel model)
    {
        try
        {
            Map<String, String> aliases = model.aliases();

            if (aliases == null)
                return Map.of();

            Map<String, String> out = new LinkedHashMap<>();

            for (Map.Entry<String, String> entry : aliases.entrySet())
            {
                if (entry.getKey() != null && entry.getValue() != null)
                    out.put(entry.getKey(), entry.getValue());
            }

            return out;
        }
        catch (RuntimeException e)
        {
            return Map.of();
        }
    }

    // ---------------- reflection scan ----------------

    private static Map<String, ScannedMember> scanAnnotated(Class<?> entity)
    {
        Map<String, ScannedMember> out = new LinkedHashMap<>();

        for (Class<?> type : FieldAccess.hierarchy(entity))
        {
            // record components
            if (type.isRecord())
            {
                RecordComponent[] components = type.getRecordComponents();

                if (components != null)
                {
                    for (RecordComponent component : components)
                    {
                        Filterable ann = component.getAnnotation(Filterable.class);
                        boolean not = component.isAnnotationPresent(NotFilterable.class);

                        if (ann != null || not)
                        {
                            addScanned(out, entity, component.getName(),
                                component.getType(), ann, not);
                        }
                    }
                }
            }

            // fields
            for (Field field : type.getDeclaredFields())
            {
                if (field.isSynthetic())
                    continue;

                if (Modifier.isStatic(field.getModifiers()))
                    continue;

                if (Modifier.isTransient(field.getModifiers()))
                    continue; // transient no filtrable

                Filterable ann = field.getAnnotation(Filterable.class);
                boolean not = field.isAnnotationPresent(NotFilterable.class);

                if (ann == null && !not)
                    continue;

                addScanned(out, entity, field.getName(), field.getType(), ann, not);
            }

            // methods (getters JPA-style + accesores)
            for (Method method : type.getDeclaredMethods())
            {
                if (method.isSynthetic() || method.isBridge())
                    continue;

                if (Modifier.isStatic(method.getModifiers()))
                    continue;

                if (method.getParameterCount() != 0)
                    continue;

                if (method.getReturnType() == void.class || method.getReturnType() == Void.class)
                    continue;

                Filterable ann = method.getAnnotation(Filterable.class);
                boolean not = method.isAnnotationPresent(NotFilterable.class);

                if (ann == null && !not)
                    continue;

                String name = derivedMethodName(type, method);

                if (name == null || name.isBlank())
                    continue; // no legible => falla cerrado

                addScanned(out, entity, name, method.getReturnType(), ann, not);
            }
        }

        // filtrar reservados + no legible; calcular 'filterable'
        out.values().removeIf(m -> RESERVED_FIELDS.contains(m.name) || !m.readable);

        for (ScannedMember member : out.values())
            member.filterable = member.readable && !member.conflict && !member.notFilterable;

        return out;
    }

    /**
     * Nombres de miembros legibles del modelo para {@link FilterPolicy#OPEN};
     * {@link NotFilterable} se aplica despues en {@link #build}.
     */
    private static Set<String> scanOpenReadableNames(Class<?> entity)
    {
        Set<String> candidates = new LinkedHashSet<>();

        for (Class<?> type : FieldAccess.hierarchy(entity))
        {
            if (type.isRecord())
            {
                RecordComponent[] components = type.getRecordComponents();

                if (components != null)
                {
                    for (RecordComponent component : components)
                    {
                        if (!RESERVED_FIELDS.contains(component.getName()))
                            candidates.add(component.getName());
                    }
                }
            }

            for (Field field : type.getDeclaredFields())
            {
                if (field.isSynthetic() || Modifier.isStatic(field.getModifiers())
                    || Modifier.isTransient(field.getModifiers()))
                    continue;

                if (!RESERVED_FIELDS.contains(field.getName()))
                    candidates.add(field.getName());
            }

            for (Method method : type.getDeclaredMethods())
            {
                if (method.isSynthetic() || method.isBridge()
                    || Modifier.isStatic(method.getModifiers())
                    || method.getParameterCount() != 0
                    || method.getReturnType() == void.class
                    || method.getReturnType() == Void.class)
                    continue;

                String name = derivedMethodName(type, method);

                if (name != null && !name.isBlank() && !RESERVED_FIELDS.contains(name))
                    candidates.add(name);
            }
        }

        Set<String> readable = new LinkedHashSet<>();

        for (String name : candidates)
        {
            if (memberReadable(entity, name))
                readable.add(name);
        }

        return readable;
    }

    private static void addScanned(
        Map<String, ScannedMember> out, Class<?> entity,
        String name, Class<?> type, Filterable ann, boolean notFilterable)
    {
        if (name == null || name.isBlank() || RESERVED_FIELDS.contains(name))
            return;

        ScannedMember member = out.computeIfAbsent(name, n -> new ScannedMember(n));

        // legible por las mismas reglas que InMemoryFilter
        member.readable = member.readable || memberReadable(entity, name);
        if (member.type == null)
            member.type = memberType(entity, name) != null ? memberType(entity, name) : type;

        if (notFilterable)
            member.notFilterable = true;

        if (ann != null)
            member.merge(ann);
    }

    private static String derivedMethodName(Class<?> type, Method method)
    {
        String name = method.getName();

        // accesor de record
        if (type.isRecord())
        {
            RecordComponent[] components = type.getRecordComponents();

            if (components != null)
            {
                for (RecordComponent component : components)
                {
                    if (component.getName().equals(name))
                    return name;
                }
            }
        }

        // getter JavaBeans getX / isX
        if (name.length() > 3 && name.startsWith("get") && Character.isUpperCase(name.charAt(3)))
            return decapitalize(name.substring(3));

        if (name.length() > 2 && name.startsWith("is") && Character.isUpperCase(name.charAt(2))
            && isBoolean(method.getReturnType()))
            return decapitalize(name.substring(2));

        // nombre de metodo como nombre de campo (si es legible)
        return name;
    }

    private static boolean isBoolean(Class<?> type)
    {
        return type == boolean.class || type == Boolean.class;
    }

    private static String decapitalize(String name)
    {
        if (name.isEmpty())
            return name;

        // patron JavaBeans: si las dos primeras letras son mayusculas, no tocar
        if (name.length() > 1
            && Character.isUpperCase(name.charAt(0))
            && Character.isUpperCase(name.charAt(1)))
            return name;

        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    // ---------------- readability / member resolution ----------------

    private static boolean memberReadable(Class<?> type, String name)
    {
        return memberType(type, name) != null;
    }

    /**
     * Tipo del miembro legible, resuelto por {@link FieldAccess}: la misma
     * resolucion (componente de record -&gt; getter {@code getX}/{@code isX}
     * -&gt; campo; herencia; no se requiere {@code public}) que usa
     * {@code InMemoryFilter} para leer valores.
     */
    private static Class<?> memberType(Class<?> type, String name)
    {
        return FieldAccess.resolve(type, name).map(FieldAccess::type).orElse(null);
    }

    // ---------------- nested ----------------

    private boolean nestedFlag(String root)
    {
        ScannedMember member = scannedAnnotated.get(root);

        return member != null && member.nested;
    }

    private static FilterableFields nestedFields(Class<?> type, FilterPolicy policy)
    {
        try
        {
            return FilterableFields.of(type).withPolicy(policy);
        }
        catch (RuntimeException e)
        {
            return emptyNested(type, policy); // tipo no resoluble => falla cerrado
        }
    }

    private static FilterableFields emptyNested(Class<?> type, FilterPolicy policy)
    {
        return new FilterableFields(
            type, null, false, policy, Map.of(), Set.of(), Map.of(), Set.of());
    }

    /**
     * Ruta {@code a.b.c} resoluble estructuralmente; no abre campo inexistente;
     * tipo no resoluble => no; reservado => no; proteccion contra ciclos.
     */
    private static boolean resolvablePath(Class<?> entity, String path)
    {
        if (path == null || path.isBlank() || RESERVED_FIELDS.contains(path))
            return false;

        String[] segments = path.split("\\.");

        if (segments.length < 2)
            return memberReadable(entity, path);

        Class<?> current = entity;

        if (current == null)
            return false;

        Set<Class<?>> seen = new LinkedHashSet<>();
        seen.add(current);

        for (int i = 0; i < segments.length; i++)
        {
            String segment = segments[i];

            if (segment.isBlank() || RESERVED_FIELDS.contains(segment))
                return false;

            Class<?> memberType = memberType(current, segment);

            if (memberType == null)
                return false; // no abrir campo inexistente

            if (i == segments.length - 1)
                return true;

            current = memberType;

            if (!seen.add(current))
                return false; // ciclo => falla cerrado
        }

        return true;
    }

    // ---------------- operators / names helpers ----------------

    private static Set<FilterOperator> cleanOperators(Set<FilterOperator> operators)
    {
        EnumSet<FilterOperator> out = EnumSet.noneOf(FilterOperator.class);

        if (operators != null)
        {
            for (FilterOperator operator : operators)
            {
                if (operator != null)
                    out.add(operator);
            }
        }

        return out;
    }

    private static Set<FilterOperator> immutableCopy(Set<FilterOperator> operators)
    {
        return Collections.unmodifiableSet(cleanOperators(operators));
    }

    private String resolveInternalName(String externalName)
    {
        if (externalName == null)
            return null;

        String resolved = resolveAlias(externalName);

        return resolved == null ? null : resolved;
    }

    // ---------------- scanned member ----------------

    private static final class ScannedMember
    {
        private final String name;
        private boolean readable;
        private Class<?> type;
        private boolean nested;
        private Set<FilterOperator> operators = EnumSet.noneOf(FilterOperator.class); // vacio = todos
        private String externalName = "";
        private boolean conflict;
        private boolean seen;
        private boolean notFilterable;

        // filterable => escaneado + no reservado + legible + sin conflicto
        private boolean filterable;

        private ScannedMember(String name)
        {
            this.name = name;
        }

        private void merge(Filterable ann)
        {
            Set<FilterOperator> ops = normalizedOperators(ann.operators());
            String external = ann.externalName() == null ? "" : ann.externalName().trim();
            boolean nestedFlag = ann.nested();

            if (!seen)
            {
                this.operators = ops;
                this.externalName = external;
                this.nested = nestedFlag;
                this.seen = true;
            }
            else
            {
                // fusionar; conflicto => falla cerrado
                if (!this.operators.equals(ops))
                    this.conflict = true;

                if (!this.externalName.equals(external))
                    this.conflict = true;

                if (this.nested != nestedFlag)
                    this.conflict = true;
            }
        }

        private static Set<FilterOperator> normalizedOperators(FilterOperator[] operators)
        {
            EnumSet<FilterOperator> out = EnumSet.noneOf(FilterOperator.class);

            if (operators != null)
            {
                out.addAll(Arrays.stream(operators)
                    .filter(Objects::nonNull)
                    .toList());
            }

            return out;
        }
    }

    // ---------------- equality debug ----------------

    @Override
    public String toString()
    {
        return "FilterableFields{"
            + "entity=" + (entity == null ? "?" : entity.getName())
            + ", modelPresent=" + modelPresent
            + ", filterableFields=" + filterableFields
            + ", aliases=" + aliases
            + '}';
    }
}
