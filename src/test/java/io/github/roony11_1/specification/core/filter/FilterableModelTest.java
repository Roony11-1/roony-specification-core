package io.github.roony11_1.specification.core.filter;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilterableModelTest
{
    // ---------------- none() ----------------

    @Test
    void noneNoEsNull()
    {
        assertThat(FilterableModel.none()).isNotNull();
    }

    @Test
    void noneFilterableFieldsVacio()
    {
        FilterableModel model = FilterableModel.none();

        assertThat(model.filterableFields()).isEmpty();
    }

    @Test
    void noneNadaFiltrable()
    {
        FilterableModel model = FilterableModel.none();

        assertThat(model.filterableFields()).isEmpty();
        assertThat(model.filterableFields()).doesNotContain("a", "page", "size", "sort");
    }

    @Test
    void noneNoSeAmplaConDefaults()
    {
        FilterableModel model = FilterableModel.none();

        // sin campos filtrables, allowedOperators/aliases no abren nada
        assertThat(model.filterableFields()).isEmpty();
        assertThat(model.aliases()).isEmpty();
    }

    // ---------------- of(...) ----------------

    @Test
    void ofConCamposAllowlistSimple()
    {
        FilterableModel model = FilterableModel.of("a", "b");

        assertThat(model.filterableFields()).containsExactlyInAnyOrder("a", "b");
        assertThat(model.filterableFields()).hasSize(2);
    }

    @Test
    void ofPreservaOrden()
    {
        assertThat(FilterableModel.of("a", "b").filterableFields()).containsExactly("a", "b");
    }

    @Test
    void ofSinCamposVacio()
    {
        assertThat(FilterableModel.of().filterableFields()).isEmpty();
    }

    @Test
    void ofArrayNullVacio()
    {
        assertThat(FilterableModel.of((String[]) null).filterableFields()).isEmpty();
    }

    @Test
    void ofArrayVacioVacio()
    {
        assertThat(FilterableModel.of(new String[0]).filterableFields()).isEmpty();
    }

    @Test
    void ofEliminaDuplicados()
    {
        assertThat(FilterableModel.of("a", "a", "b").filterableFields()).containsExactly("a", "b");
    }

    @Test
    void ofIgnoraElementosNull()
    {
        assertThat(FilterableModel.of("a", null, "b").filterableFields()).containsExactly("a", "b");
    }

    @Test
    void ofNoEsNull()
    {
        assertThat(FilterableModel.of("a")).isNotNull();
        assertThat(FilterableModel.of()).isNotNull();
        assertThat(FilterableModel.of((String[]) null)).isNotNull();
    }

    @Test
    void ofSinAliasNiOperadoresExtra()
    {
        FilterableModel model = FilterableModel.of("a", "b");

        assertThat(model.aliases()).isEmpty();
        assertThat(model.allowedOperators("a")).isEqualTo(EnumSet.allOf(FilterOperator.class));
        assertThat(model.allowedOperators("b")).isEqualTo(EnumSet.allOf(FilterOperator.class));
    }

    // ---------------- defaults ----------------

    @Test
    void allowedOperatorsDefaultTodosLosOperadores()
    {
        FilterableModel model = minimalModel();

        assertThat(model.allowedOperators("cualquierCampo"))
            .isEqualTo(EnumSet.allOf(FilterOperator.class));
        assertThat(model.allowedOperators("cualquierCampo"))
            .containsExactlyInAnyOrder(FilterOperator.values());
    }

    @Test
    void allowedOperatorsDefaultNoRestingeExtraPorCampo()
    {
        FilterableModel model = minimalModel();

        assertThat(model.allowedOperators("a")).isEqualTo(model.allowedOperators("otro"));
    }

    @Test
    void aliasesDefaultMapOfVacio()
    {
        FilterableModel model = minimalModel();

        assertThat(model.aliases()).isEmpty();
        assertThat(model.aliases()).isEqualTo(Map.of());
    }

    // ---------------- override ----------------

    @Test
    void overrideAllowedOperators()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("a");
            }

            @Override
            public Set<FilterOperator> allowedOperators(String field)
            {
                return EnumSet.of(FilterOperator.EQ);
            }
        };

        assertThat(model.allowedOperators("a")).containsExactly(FilterOperator.EQ);
        assertThat(model.allowedOperators("a")).doesNotContain(FilterOperator.LIKE);
    }

    @Test
    void overrideAllowedOperatorsPorCampo()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("a", "b");
            }

            @Override
            public Set<FilterOperator> allowedOperators(String field)
            {
                return "a".equals(field)
                    ? EnumSet.of(FilterOperator.EQ)
                    : EnumSet.allOf(FilterOperator.class);
            }
        };

        assertThat(model.allowedOperators("a")).containsExactly(FilterOperator.EQ);
        assertThat(model.allowedOperators("b")).isEqualTo(EnumSet.allOf(FilterOperator.class));
    }

    @Test
    void overrideAliases()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("nombre");
            }

            @Override
            public Map<String, String> aliases()
            {
                return Map.of("name", "nombre");
            }
        };

        assertThat(model.aliases()).containsExactly(Map.entry("name", "nombre"));
    }

    // ---------------- inmutabilidad / copias ----------------

    @Test
    void filterableFieldsDevueltoInmutable()
    {
        FilterableModel model = FilterableModel.of("a", "b");

        assertThatThrownBy(() -> model.filterableFields().add("c"))
            .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> model.filterableFields().remove("a"))
            .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> model.filterableFields().clear())
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void filterableFieldsVacioDevueltoInmutable()
    {
        FilterableModel model = FilterableModel.none();

        assertThatThrownBy(() -> model.filterableFields().add("c"))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void aliasesDevueltoInmutable()
    {
        FilterableModel model = minimalModel();

        assertThatThrownBy(() -> model.aliases().put("x", "y"))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void ofCopiaDefensivaDelArrayOrigen()
    {
        String[] fields = { "a", "b" };
        FilterableModel model = FilterableModel.of(fields);

        fields[0] = "z";
        fields[1] = "z";

        assertThat(model.filterableFields()).containsExactly("a", "b");
    }

    @Test
    void filterableFieldsDevuelveCopiaEstableEntreLlamadas()
    {
        FilterableModel model = FilterableModel.of("a", "b");

        Set<String> first = model.filterableFields();
        Set<String> second = model.filterableFields();

        assertThat(first).isEqualTo(second);
        assertThat(first).isEqualTo(Set.of("a", "b"));
    }

    @Test
    void mutarAllowedOperatorsDevueltoNoAfectaAlModelo()
    {
        FilterableModel model = FilterableModel.of("a");

        Set<FilterOperator> returned = model.allowedOperators("a");
        returned.clear();
        returned.add(FilterOperator.EQ);

        assertThat(model.allowedOperators("a")).isEqualTo(EnumSet.allOf(FilterOperator.class));
    }

    @Test
    void allowedOperatorsDevuelveCopiaNuevaCadaLlamada()
    {
        FilterableModel model = minimalModel();

        Set<FilterOperator> first = model.allowedOperators("a");
        Set<FilterOperator> second = model.allowedOperators("a");

        assertThat(first).isNotSameAs(second);
        assertThat(first).isEqualTo(second);
    }

    // ---------------- nomenclatura ----------------

    @Test
    void elNombreDeLaInterfazEsFilterableModel()
    {
        assertThat(FilterableModel.class.getSimpleName()).isEqualTo("FilterableModel");
        assertThat(FilterableModel.class.getName())
            .isEqualTo("io.github.roony11_1.specification.core.filter.FilterableModel");
    }

    // ---------------- helpers ----------------

    private static FilterableModel minimalModel()
    {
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
