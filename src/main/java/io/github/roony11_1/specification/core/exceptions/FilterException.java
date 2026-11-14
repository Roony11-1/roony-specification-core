package io.github.roony11_1.specification.core.exceptions;

import java.util.Objects;

/**
 * Error del dominio de filtros.
 * <p>
 * Ademas del mensaje, expone el {@link FilterErrorCode} y el campo afectado,
 * para que los adaptadores puedan construir respuestas estructuradas sin
 * interpretar texto libre.
 */
public class FilterException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    private final FilterErrorCode code;
    private final String field;
    private final String detail;

    public FilterException(String detail)
    {
        this(null, null, detail, null);
    }

    public FilterException(String detail, Throwable cause)
    {
        this(null, null, detail, cause);
    }

    public FilterException(FilterErrorCode code, String detail)
    {
        this(code, null, detail, null);
    }

    public FilterException(FilterErrorCode code, String detail, Throwable cause)
    {
        this(code, null, detail, cause);
    }

    public FilterException(FilterErrorCode code, String field, String detail)
    {
        this(code, field, detail, null);
    }

    public FilterException(FilterErrorCode code, String field, String detail, Throwable cause)
    {
        super(buildMessage(code, field, detail), cause);
        this.code = code;
        this.field = field;
        this.detail = Objects.requireNonNull(detail, "detail");
    }

    private static String buildMessage(FilterErrorCode code, String field, String detail)
    {
        StringBuilder message = new StringBuilder("Error en filtro");

        if (code != null)
            message.append(" [").append(code.name()).append(']');

        message.append(": ");

        if (field != null && !field.isBlank())
            message.append(field).append(": ");

        return message.append(detail).toString();
    }

    public FilterErrorCode getCode()
    {
        return code;
    }

    public String getField()
    {
        return field;
    }

    public String getDetail()
    {
        return detail;
    }

    /**
     * Devuelve una copia con el campo asociado cuando la excepcion se origino
     * en una capa que no lo conocia (por ejemplo, un conversor de valores).
     */
    public FilterException withField(String field)
    {
        if (this.field != null || field == null || field.isBlank())
            return this;

        return new FilterException(code, field, detail, getCause());
    }
}
