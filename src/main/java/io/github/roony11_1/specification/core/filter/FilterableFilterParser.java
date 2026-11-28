package io.github.roony11_1.specification.core.filter;

import java.util.Objects;
import java.util.Optional;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.parser.DefaultFilterParser;
import io.github.roony11_1.specification.core.parser.IFilterParser;

/**
 * {@link IFilterParser} que <b>rechaza</b> campos no filtrables y operadores
 * no permitidos sobre un modelo, delegando el resto de la sintaxis a un parser
 * base.
 * <p>
 * <b>Estrategia hibrida</b> (ver {@link Filterable} + {@link FilterableModel}):
 * el conjunto de campos filtrables y los operadores por campo se resuelven con
 * {@link FilterableFields}. <b>Default-deny:</b> sin {@code @Filterable} ni
 * {@link FilterableModel}, nada es filtrable; campo no declarado, nombre mal
 * escrito, alias que no abre, {@code page}/{@code size}/{@code sort} =>
 * {@link FilterException} {@link FilterErrorCode#INVALID_FIELD}; operador
 * conocido-pero-no-permitido => {@link FilterException}
 * {@link FilterErrorCode#INVALID_OPERATOR}. <b>No se enumera al cliente</b> la
 * allowlist. El check se hace siempre sobre el <b>nombre interno tras alias</b>
 * ({@link FilterableFields#resolveAlias(String)}); un alias no abre un campo no
 * declarado. El operador se chequea sobre {@link FilterCondition#getOperator()}
 * ya normalizado ({@code fromToken}, {@code neq}/{@code equals},
 * case-insensitive); la aridad la sigue validando {@link FilterCondition} aguas
 * abajo ({@code INVALID_ARITY}, {@code MISSING_VALUE}, {@code INVALID_VALUE}…).
 * <p>
 * <b>Orden fijo de chequeos</b> (ver plan): (1) campo no blank + alias→interno;
 * (2) {@code !isFilterable(interno)} => {@code INVALID_FIELD}; (3) raw
 * {@code null}/{@code ""} => {@link Optional#empty()} <b>sin</b> crear condicion
 * (no salta el check de campo); (4) delegar en base sobre nombre interno;
 * propaga {@link FilterException} del base; (5) operador no permitido =>
 * {@code INVALID_OPERATOR}; (6) reescribir {@code field}=interno; (7)
 * {@code Optional} resultado ({@code empty} pasa).
 * <p>
 * <b>Opt-in:</b> no reemplaza {@link DefaultFilterParser} por defecto; las
 * firmas {@code parse(field, rawValue)} actuales no cambian. Rechazo en core,
 * no en query-params ni Spring. <b>No es control de acceso BD</b>: allowlist de
 * entrada; la capa de persistencia no debe confiar solo en esto. Sin nueva
 * dependencia; sin enumeracion de error nueva.
 */
public final class FilterableFilterParser implements IFilterParser
{
    private final FilterableFields fields;
    private final IFilterParser baseParser;

    /**
     * Parser restringido por {@code fields} con base
     * {@link DefaultFilterParser#withDefaults()}.
     *
     * @throws NullPointerException si {@code fields} es {@code null}
     */
    public FilterableFilterParser(FilterableFields fields)
    {
        this(fields, DefaultFilterParser.withDefaults());
    }

    /**
     * Parser restringido por {@code fields} con parser base custom para
     * sintaxis/valores; la allowlist se aplica encima.
     *
     * @throws NullPointerException si {@code fields} o {@code baseParser} es {@code null}
     */
    public FilterableFilterParser(FilterableFields fields, IFilterParser baseParser)
    {
        this.fields = Objects.requireNonNull(fields, "fields must not be null");
        this.baseParser = Objects.requireNonNull(baseParser, "baseParser must not be null");
    }

    /**
     * {@code FilterableFilterParser} para {@code entityType} con
     * {@link FilterableFields#of(Class)} y base {@link DefaultFilterParser#withDefaults()}.
     *
     * @throws NullPointerException si {@code entityType} es {@code null}
     */
    public static FilterableFilterParser of(Class<?> entityType)
    {
        Objects.requireNonNull(entityType, "entityType must not be null");

        return new FilterableFilterParser(FilterableFields.of(entityType));
    }

    @Override
    public Optional<FilterCondition> parse(String field, String rawValue)
    {
        // (1) campo no blank + alias -> interno
        if (field == null || field.isBlank())
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, field, "Campo no filtrable");

        String internal = fields.resolveAlias(field);

        // (2) default-deny; nombre interno tras alias; un alias no abre no declarado
        if (internal == null || internal.isBlank() || !fields.isFilterable(internal))
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, field, "Campo no filtrable");

        // (3) raw null/"" -> Optional.empty (sin crear condicion; no salta check de campo)
        if (rawValue == null || rawValue.isEmpty())
            return Optional.empty();

        // (4) delegar en base sobre nombre interno; propaga FilterException del base
        Optional<FilterCondition> parsed = baseParser.parse(internal, rawValue);

        if (parsed == null || parsed.isEmpty())
            return Optional.empty(); // base Optional.empty pasa

        FilterCondition condition = parsed.get();

        // (5) operador no permitido (sobre getOperator() normalizado)
        if (!fields.allowedOperators(internal).contains(condition.getOperator()))
            throw new FilterException(
                FilterErrorCode.INVALID_OPERATOR, field, "Operador no permitido para el campo");

        // (6) reescribir field = interno; (7) Optional resultado
        FilterCondition rewritten = new FilterCondition(
            internal, condition.getOperator(), condition.getValue(), condition.getValue2());

        return Optional.of(rewritten);
    }
}
