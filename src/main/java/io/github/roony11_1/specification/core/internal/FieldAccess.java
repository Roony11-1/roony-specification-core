package io.github.roony11_1.specification.core.internal;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

/**
 * Acceso por reflexion a un miembro legible de un tipo (componente de
 * record, getter {@code getX()}/{@code isX()} o campo declarado), con su
 * nombre y su tipo declarado.
 * <p>
 * Es la <b>unica</b> resolucion de miembros del core: {@code InMemoryFilter}
 * la usa para leer valores y {@code FilterableFields} para determinar
 * legibilidad y tipo declarado, de modo que ambas capas coinciden siempre
 * en que campos existen y de que tipo son. Orden de resolucion:
 * componente de record, getter, campo; recorriendo la jerarquia (superclases
 * e interfaces, sin {@code Object}); no se requiere {@code public}. Los
 * campos y metodos {@code static} o sinteticos no son legibles.
 *
 * @implNote Interno. No forma parte del contrato estable del core; puede
 *           cambiar sin aviso entre versiones 2.x.
 */
public final class FieldAccess
{
    private final String name;
    private final Class<?> type;
    private final Function<Object, Object> reader;

    private FieldAccess(String name, Class<?> type, Function<Object, Object> reader)
    {
        this.name = name;
        this.type = type;
        this.reader = reader;
    }

    /**
     * Resuelve el miembro legible {@code field} de {@code type}.
     *
     * @return el acceso, o vacio si no existe miembro legible con ese nombre
     */
    public static Optional<FieldAccess> resolve(Class<?> type, String field)
    {
        if (type == null || field == null || field.isBlank())
            return Optional.empty();

        if (type.isRecord())
        {
            RecordComponent[] components = type.getRecordComponents();

            if (components != null)
            {
                for (RecordComponent component : components)
                {
                    if (component.getName().equals(field))
                    {
                        Method accessor = component.getAccessor();
                        accessor.setAccessible(true);

                        return Optional.of(new FieldAccess(
                            field, component.getType(), target -> invoke(accessor, target, field)));
                    }
                }
            }
        }

        Method getter = findGetter(type, field);

        if (getter != null)
        {
            getter.setAccessible(true);

            return Optional.of(new FieldAccess(
                field, getter.getReturnType(), target -> invoke(getter, target, field)));
        }

        Field declared = findField(type, field);

        if (declared != null && !Modifier.isStatic(declared.getModifiers()))
        {
            declared.setAccessible(true);

            return Optional.of(new FieldAccess(
                field, declared.getType(), target -> readField(declared, target, field)));
        }

        return Optional.empty();
    }

    /**
     * Jerarquia de {@code type} en orden de recorrido por amplitud: el tipo,
     * su superclase, sus interfaces, y asi recursivamente. Excluye
     * {@code Object}.
     */
    public static List<Class<?>> hierarchy(Class<?> type)
    {
        List<Class<?>> out = new ArrayList<>();

        if (type == null)
            return out;

        Set<Class<?>> seen = new LinkedHashSet<>();
        Deque<Class<?>> queue = new ArrayDeque<>();

        queue.add(type);

        while (!queue.isEmpty())
        {
            Class<?> current = queue.pollFirst();

            if (current == null || current == Object.class || !seen.add(current))
                continue;

            out.add(current);

            Class<?> superclass = current.getSuperclass();

            if (superclass != null)
                queue.add(superclass);

            for (Class<?> iface : current.getInterfaces())
                queue.add(iface);
        }

        return out;
    }

    /** Nombre del miembro (tal como se pidio resolverlo). */
    public String name()
    {
        return name;
    }

    /** Tipo declarado del miembro (puede ser primitivo). */
    public Class<?> type()
    {
        return type;
    }

    /** Lee el valor del miembro sobre {@code target}. */
    public Object read(Object target)
    {
        Objects.requireNonNull(target, "target must not be null");

        return reader.apply(target);
    }

    private static Method findGetter(Class<?> type, String field)
    {
        if (field.isEmpty())
            return null;

        String suffix = Character.toUpperCase(field.charAt(0)) + field.substring(1);

        for (String prefix : List.of("get", "is"))
        {
            String methodName = prefix + suffix;

            for (Class<?> current : hierarchy(type))
            {
                try
                {
                    Method method = current.getDeclaredMethod(methodName);

                    if (method.getParameterCount() == 0
                        && method.getReturnType() != void.class
                        && method.getReturnType() != Void.class
                        && !Modifier.isStatic(method.getModifiers())
                        && !method.isSynthetic()
                        && !method.isBridge())
                        return method;
                }
                catch (NoSuchMethodException ignored)
                {
                    // siguiente candidato de la jerarquia
                }
            }
        }

        return null;
    }

    private static Field findField(Class<?> type, String field)
    {
        for (Class<?> current : hierarchy(type))
        {
            try
            {
                return current.getDeclaredField(field);
            }
            catch (NoSuchFieldException ignored)
            {
                // siguiente en la jerarquia
            }
        }

        return null;
    }

    private static Object readField(Field field, Object target, String name)
    {
        try
        {
            return field.get(target);
        }
        catch (IllegalAccessException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, name,
                "No se puede acceder al campo '" + name + "'", e);
        }
    }

    private static Object invoke(Method method, Object target, String field)
    {
        try
        {
            return method.invoke(target);
        }
        catch (IllegalAccessException e)
        {
            throw new FilterException(
                FilterErrorCode.INVALID_FIELD, field,
                "No se puede acceder al campo '" + field + "'", e);
        }
        catch (InvocationTargetException e)
        {
            Throwable cause = e.getCause() != null ? e.getCause() : e;

            throw new FilterException(
                FilterErrorCode.INVALID_VALUE, field,
                "Error leyendo el campo '" + field + "': " + cause.getMessage(), cause);
        }
    }
}
