package io.github.roony11_1.specification.core.filter;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilterConditionsTest
{
    private static FilterCondition condition(String field)
    {
        return new FilterCondition(field, FilterOperator.EQ, "x");
    }

    // ---------------- estado inicial ----------------

    @Test
    void coleccionNuevaEstaVacia()
    {
        FilterConditions conditions = new FilterConditions();

        assertThat(conditions.isEmpty()).isTrue();
        assertThat(conditions.size()).isZero();
        assertThat(conditions.getConditions()).isEmpty();
    }

    @Test
    void constructorConListaNulaDevuelveColeccionVacia()
    {
        FilterConditions conditions = new FilterConditions(null);

        assertThat(conditions.isEmpty()).isTrue();
    }

    @Test
    void constructorCopiaLaListaRecibida()
    {
        List<FilterCondition> original = new ArrayList<>();
        original.add(condition("a"));

        FilterConditions conditions = new FilterConditions(original);
        original.add(condition("b"));

        assertThat(conditions.size()).isEqualTo(1);
    }

    // ---------------- add ----------------

    @Test
    void addDevuelveLaMismaInstancia()
    {
        FilterConditions conditions = new FilterConditions();

        assertThat(conditions.add(condition("a"))).isSameAs(conditions);
    }

    @Test
    void addNuloLanzaNullPointerException()
    {
        FilterConditions conditions = new FilterConditions();

        assertThatThrownBy(() -> conditions.add(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("condition");
    }

    @Test
    void conservaElOrdenDeInsercion()
    {
        FilterConditions conditions = new FilterConditions()
            .add(condition("a"))
            .add(condition("b"))
            .add(condition("c"));

        assertThat(conditions.getConditions())
            .extracting(FilterCondition::getField)
            .containsExactly("a", "b", "c");
    }

    // ---------------- addAll ----------------

    @Test
    void addAllNuloNoHaceNada()
    {
        FilterConditions conditions = new FilterConditions().add(condition("a"));

        conditions.addAll(null);

        assertThat(conditions.size()).isEqualTo(1);
    }

    @Test
    void addAllAgregaTodosLosElementos()
    {
        FilterConditions conditions = new FilterConditions()
            .addAll(List.of(condition("a"), condition("b")));

        assertThat(conditions.size()).isEqualTo(2);
    }

    @Test
    void addAllConElementoNuloLanzaNullPointerException()
    {
        List<FilterCondition> list = new ArrayList<>();
        list.add(condition("a"));
        list.add(null);

        FilterConditions conditions = new FilterConditions();

        assertThatThrownBy(() -> conditions.addAll(list))
            .isInstanceOf(NullPointerException.class);
    }

    // ---------------- snapshot ----------------

    @Test
    void getConditionsDevuelveUnaCopiaInmutable()
    {
        FilterConditions conditions = new FilterConditions();
        List<FilterCondition> snapshot = conditions.getConditions();

        conditions.add(condition("a"));

        assertThat(snapshot).isEmpty();
        assertThatThrownBy(() -> snapshot.add(condition("b")))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    // ---------------- utilidades ----------------

    @Test
    void ofCreaColeccionConCondiciones()
    {
        FilterConditions conditions = FilterConditions.of(condition("a"), condition("b"));

        assertThat(conditions.size()).isEqualTo(2);
    }

    @Test
    void ofSinArgumentosDevuelveColeccionVacia()
    {
        assertThat(FilterConditions.of()).isEmpty();
    }

    @Test
    void copyOfCopiaLaLista()
    {
        List<FilterCondition> original = new ArrayList<>();
        original.add(condition("a"));

        FilterConditions conditions = FilterConditions.copyOf(original);
        original.clear();

        assertThat(conditions.size()).isEqualTo(1);
    }

    @Test
    void esIterable()
    {
        FilterConditions conditions = FilterConditions.of(condition("a"), condition("b"));
        List<String> fields = new ArrayList<>();

        for (FilterCondition condition : conditions)
            fields.add(condition.getField());

        assertThat(fields).containsExactly("a", "b");
    }

    @Test
    void exponeStream()
    {
        FilterConditions conditions = FilterConditions.of(condition("a"), condition("b"));

        assertThat(conditions.stream().map(FilterCondition::getField))
            .containsExactly("a", "b");
    }

    @Test
    void igualdadPorContenido()
    {
        FilterConditions first = FilterConditions.of(condition("a"));
        FilterConditions second = FilterConditions.of(condition("a"));
        FilterConditions third = FilterConditions.of(condition("b"));

        assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
        assertThat(first).isNotEqualTo(third);
    }

    @Test
    void toStringMencionaElTipo()
    {
        assertThat(new FilterConditions()).hasToString("FilterConditions[]");
    }

    @Test
    void streamEstaVacioSinCondiciones()
    {
        assertThat(new FilterConditions().stream()).isEmpty();
    }
}
