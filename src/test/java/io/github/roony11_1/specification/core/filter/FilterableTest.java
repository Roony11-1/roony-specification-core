package io.github.roony11_1.specification.core.filter;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FilterableTest
{
    // ---------------- fixtures ----------------

    static class ClaseDePrueba
    {
        @Filterable
        String anotado;

        String noAnotado;

        @Filterable
        public String getAnotadoGetter()
        {
            return anotado;
        }

        public String getNoAnotadoGetter()
        {
            return noAnotado;
        }
    }

    static class AnotacionesExplicitas
    {
        @Filterable(operators = { FilterOperator.EQ }, externalName = "nombrePublico", nested = true)
        String campo;
    }

    record Registro(
        @Filterable String anotado,
        String noAnotado)
    {
    }

    record RegistroGetter(
        String valor)
    {
        @Filterable
        @Override
        public String valor()
        {
            return valor;
        }
    }

    // ---------------- presencia / ausencia ----------------

    @Test
    void filterablePresenteEnCampo()
    {
        Field field = declaredField(ClaseDePrueba.class, "anotado");

        assertThat(field.getAnnotation(Filterable.class)).isNotNull();
    }

    @Test
    void filterableAusenteEnCampoNoAnotado()
    {
        Field field = declaredField(ClaseDePrueba.class, "noAnotado");

        assertThat(field.getAnnotation(Filterable.class)).isNull();
    }

    @Test
    void filterableAusenteEnClaseSinAnotaciones()
    {
        assertThat(declaredField(Registro.class, "noAnotado").getAnnotation(Filterable.class)).isNull();
    }

    // ---------------- targets ----------------

    @Test
    void targetIncluyeFieldMethodYRecordComponent()
    {
        Target target = Filterable.class.getAnnotation(Target.class);

        assertThat(target).isNotNull();
        assertThat(target.value()).containsExactlyInAnyOrder(
            ElementType.FIELD,
            ElementType.METHOD,
            ElementType.RECORD_COMPONENT);
    }

    @Test
    void anotacionEnCampoFIELD()
    {
        assertThat(declaredField(ClaseDePrueba.class, "anotado").getAnnotation(Filterable.class)).isNotNull();
    }

    @Test
    void anotacionEnMetodoMETHOD()
    {
        Method getter = declaredMethod(ClaseDePrueba.class, "getAnotadoGetter");

        assertThat(getter.getAnnotation(Filterable.class)).isNotNull();
    }

    @Test
    void metodoSinAnotacionNoCuenta()
    {
        Method getter = declaredMethod(ClaseDePrueba.class, "getNoAnotadoGetter");

        assertThat(getter.getAnnotation(Filterable.class)).isNull();
    }

    @Test
    void anotacionEnRecordComponentRECORD_COMPONENT()
    {
        RecordComponent[] components = Registro.class.getRecordComponents();

        assertThat(components).hasSize(2);
        assertThat(components[0].getName()).isEqualTo("anotado");
        assertThat(components[0].getAnnotation(Filterable.class)).isNotNull();
        assertThat(components[1].getName()).isEqualTo("noAnotado");
        assertThat(components[1].getAnnotation(Filterable.class)).isNull();
    }

    @Test
    void anotacionEnGetterDeRecord()
    {
        Method accessor = declaredMethod(RegistroGetter.class, "valor");

        assertThat(accessor.getAnnotation(Filterable.class)).isNotNull();
    }

    // ---------------- retencion / documentacion ----------------

    @Test
    void retencionRUNTIME()
    {
        Retention retention = Filterable.class.getAnnotation(Retention.class);

        assertThat(retention).isNotNull();
        assertThat(retention.value()).isEqualTo(RetentionPolicy.RUNTIME);
    }

    @Test
    void anotacionDocumented()
    {
        assertThat(Filterable.class.isAnnotationPresent(Documented.class)).isTrue();
    }

    // ---------------- defaults ----------------

    @Test
    void defaultsOperatorsVacioExternalNameVacioNestedFalse()
    {
        Filterable annotation = declaredField(ClaseDePrueba.class, "anotado").getAnnotation(Filterable.class);

        assertThat(annotation.operators()).isEmpty();
        assertThat(annotation.externalName()).isEmpty();
        assertThat(annotation.nested()).isFalse();
    }

    // ---------------- valores explicitos ----------------

    @Test
    void operatorsEQSeLee()
    {
        Filterable annotation = declaredField(AnotacionesExplicitas.class, "campo").getAnnotation(Filterable.class);

        assertThat(annotation.operators()).containsExactly(FilterOperator.EQ);
    }

    @Test
    void externalNameSeLee()
    {
        Filterable annotation = declaredField(AnotacionesExplicitas.class, "campo").getAnnotation(Filterable.class);

        assertThat(annotation.externalName()).isEqualTo("nombrePublico");
    }

    @Test
    void nestedTrueSeLee()
    {
        Filterable annotation = declaredField(AnotacionesExplicitas.class, "campo").getAnnotation(Filterable.class);

        assertThat(annotation.nested()).isTrue();
    }

    // ---------------- nombre ----------------

    @Test
    void elNombreDeLaAnotacionEsFilterable()
    {
        assertThat(Filterable.class.getSimpleName()).isEqualTo("Filterable");
        assertThat(Filterable.class.getName())
            .isEqualTo("io.github.roony11_1.specification.core.filter.Filterable");
    }

    // ---------------- helpers ----------------

    private static Field declaredField(Class<?> type, String name)
    {
        try
        {
            return type.getDeclaredField(name);
        }
        catch (NoSuchFieldException e)
        {
            throw new AssertionError("No existe el campo " + name + " en " + type, e);
        }
    }

    private static Method declaredMethod(Class<?> type, String name)
    {
        try
        {
            return type.getDeclaredMethod(name);
        }
        catch (NoSuchMethodException e)
        {
            throw new AssertionError("No existe el metodo " + name + " en " + type, e);
        }
    }
}
