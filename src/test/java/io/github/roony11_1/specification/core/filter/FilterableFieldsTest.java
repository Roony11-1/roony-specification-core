package io.github.roony11_1.specification.core.filter;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilterableFieldsTest
{
    private static final Set<FilterOperator> ALL = EnumSet.allOf(FilterOperator.class);

    // ---------------- fixtures ----------------

    static class SimpleBean
    {
        @Filterable
        String name;

        @Filterable
        int age;

        String secret;

        transient @Filterable String cached; // transient no filtrable

        @Filterable
        static String STATIC_FIELD; // static no filtrable
    }

    static class GetterBean
    {
        private String nombre;

        @Filterable
        public String getNombre()
        {
            return nombre;
        }
    }

    static class FieldAndGetter
    {
        @Filterable
        String name;

        @Filterable
        public String getName()
        {
            return name;
        }
    }

    static class BooleanBean
    {
        private boolean active;

        @Filterable
        public boolean isActive()
        {
            return active;
        }
    }

    record PersonRecord(
        @Filterable String name,
        @Filterable(operators = { FilterOperator.EQ }) int age,
        String secret)
    {
    }

    static class Base
    {
        @Filterable
        String id;
    }

    static class Derived extends Base
    {
        @Filterable
        String extra;
    }

    interface Named
    {
        @Filterable
        String name(); // no-arg accessor style; sin campo no abre si no es legible
    }

    static class Nested
    {
        @Filterable(nested = true)
        Address address;

        @Filterable
        String name;
    }

    static class Address
    {
        @Filterable
        String city;

        String zip;
    }

    static class NoNestedFlag
    {
        @Filterable
        Address address;
    }

    static class ExplicitNestedModel extends Nested implements FilterableModel
    {
        @Override
        public Set<String> filterableFields()
        {
            return Set.of("name", "address.city");
        }
    }

    static class NestedCycle
    {
        @Filterable(nested = true)
        NestedCycle next;

        @Filterable
        String label;
    }

    static class AliasBean
    {
        @Filterable(externalName = "nombre")
        String name;

        @Filterable
        String other;
    }

    // ---------------- default-deny ----------------

    @Test
    void defaultDenySinFilterableNiModelo()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.isFilterable("secret")).isFalse();
        assertThat(fields.isFilterable("nope")).isFalse();
        assertThat(fields.filterableFields()).doesNotContain("secret");
    }

    @Test
    void defaultDenyClaseSinNada()
    {
        FilterableFields fields = FilterableFields.of(String.class);

        assertThat(fields.filterableFields()).isEmpty();
        assertThat(fields.isFilterable("length")).isFalse();
        assertThat(fields.isFilterable("value")).isFalse();
    }

    @Test
    void entityNullRechazado()
    {
        assertThatThrownBy(() -> FilterableFields.of(null))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> FilterableFields.of(null, FilterableModel.none()))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void modelNullSoloAnotaciones()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class, null);

        assertThat(fields.isFilterable("name")).isTrue();
        assertThat(fields.isModelPresent()).isFalse();
    }

    @Test
    void nombreMalEscritoNoAbre()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.isFilterable("Name")).isFalse();
        assertThat(fields.isFilterable("nam")).isFalse();
        assertThat(fields.isFilterable("namee")).isFalse();
    }

    @Test
    void blankYNullNoFiltrables()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.isFilterable(null)).isFalse();
        assertThat(fields.isFilterable("")).isFalse();
        assertThat(fields.isFilterable("   ")).isFalse();
    }

    // ---------------- targets / scanner ----------------

    @Test
    void anotacionEnFIELD()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.isFilterable("name")).isTrue();
        assertThat(fields.isFilterable("age")).isTrue();
        assertThat(fields.filterableFields()).contains("name", "age");
    }

    @Test
    void anotacionEnMETHODGetter()
    {
        FilterableFields fields = FilterableFields.of(GetterBean.class);

        assertThat(fields.isFilterable("nombre")).isTrue();
    }

    @Test
    void anotacionEnRECORD_COMPONENT()
    {
        FilterableFields fields = FilterableFields.of(PersonRecord.class);

        assertThat(fields.isFilterable("name")).isTrue();
        assertThat(fields.isFilterable("age")).isTrue();
        assertThat(fields.isFilterable("secret")).isFalse();
    }

    @Test
    void getterIsXDerivado()
    {
        FilterableFields fields = FilterableFields.of(BooleanBean.class);

        assertThat(fields.isFilterable("active")).isTrue();
    }

    @Test
    void getterYCampoMismoNombreSeFusionan()
    {
        FilterableFields fields = FilterableFields.of(FieldAndGetter.class);

        assertThat(fields.isFilterable("name")).isTrue();
        assertThat(fields.filterableFields()).containsOnly("name");
    }

    @Test
    void recordVsBean()
    {
        FilterableFields record = FilterableFields.of(PersonRecord.class);
        FilterableFields bean = FilterableFields.of(SimpleBean.class);

        assertThat(record.filterableFields()).contains("name", "age");
        assertThat(bean.filterableFields()).contains("name", "age");
    }

    // ---------------- transient / static / sintetico ----------------

    @Test
    void transientNoFiltrable()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.isFilterable("cached")).isFalse();
        assertThat(fields.filterableFields()).doesNotContain("cached");
    }

    @Test
    void staticNoFiltrable()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.isFilterable("STATIC_FIELD")).isFalse();
        assertThat(fields.filterableFields()).doesNotContain("STATIC_FIELD");
    }

    // ---------------- herencia ----------------

    @Test
    void herenciaSuperclases()
    {
        FilterableFields fields = FilterableFields.of(Derived.class);

        assertThat(fields.isFilterable("id")).isTrue(); // heredado
        assertThat(fields.isFilterable("extra")).isTrue();
    }

    @Test
    void interfacesSiAplica()
    {
        FilterableFields fields = FilterableFields.of(Named.class);

        // sin campo/getter legible real no se abre (falla cerrado)
        assertThat(fields.isFilterable("name")).isFalse();
    }

    // ---------------- operadores ----------------

    @Test
    void operatorsVacioEsTodos()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.allowedOperators("name")).isEqualTo(ALL);
    }

    @Test
    void operatorsEQOnlySinLIKE()
    {
        FilterableFields fields = FilterableFields.of(PersonRecord.class);

        assertThat(fields.allowedOperators("age")).containsExactly(FilterOperator.EQ);
        assertThat(fields.allowedOperators("age")).doesNotContain(FilterOperator.LIKE);
    }

    @Test
    void operadoresCampoNoFiltrableVacio()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.allowedOperators("secret")).isEmpty();
    }

    // ---------------- alias ----------------

    @Test
    void aliasExternalNameNoBurla()
    {
        FilterableFields fields = FilterableFields.of(AliasBean.class);

        assertThat(fields.isFilterable("nombre")).isTrue(); // external
        assertThat(fields.isFilterable("name")).isTrue(); // internal tambien
        assertThat(fields.resolveAlias("nombre")).isEqualTo("name");
        assertThat(fields.aliases()).containsEntry("nombre", "name");
    }

    @Test
    void aliasNoAbreCampoNoDeclarado()
    {
        FilterableFields fields = FilterableFields.of(AliasBean.class);

        assertThat(fields.resolveAlias("nombre")).isEqualTo("name");
        assertThat(fields.isFilterable("nombre")).isTrue();
        // un alias desconocido no abre nada
        assertThat(fields.isFilterable("desconocido")).isFalse();
    }

    @Test
    void aliasDesconocidoDevueltoIgual()
    {
        FilterableFields fields = FilterableFields.of(AliasBean.class);

        assertThat(fields.resolveAlias("foo")).isEqualTo("foo");
    }

    @Test
    void aliasInternoTrasAlias()
    {
        FilterableFields fields = FilterableFields.of(AliasBean.class);

        assertThat(fields.allowedOperators("nombre")).isEqualTo(fields.allowedOperators("name"));
    }

    // ---------------- page / size / sort ----------------

    @Test
    void pageSizeSortNoSonCamposFiltrables()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThat(fields.isFilterable("page")).isFalse();
        assertThat(fields.isFilterable("size")).isFalse();
        assertThat(fields.isFilterable("sort")).isFalse();
        assertThat(fields.filterableFields()).doesNotContain("page", "size", "sort");
    }

    // ---------------- nested a.b ----------------

    @Test
    void filterableEnARaizNoImplicaAB()
    {
        FilterableFields fields = FilterableFields.of(NoNestedFlag.class);

        assertThat(fields.isFilterable("address")).isTrue();
        assertThat(fields.isFilterable("address.city")).isFalse(); // sin nested=true
    }

    @Test
    void nestedTrueYFilterableEnB()
    {
        FilterableFields fields = FilterableFields.of(Nested.class);

        assertThat(fields.isFilterable("address.city")).isTrue();
        assertThat(fields.isFilterable("address.zip")).isFalse(); // b no filtrable
        assertThat(fields.isFilterable("name.city")).isFalse();
    }

    @Test
    void filterableEnBNoAbreABSinNested()
    {
        FilterableFields fields = FilterableFields.of(NoNestedFlag.class);

        assertThat(fields.isFilterable("address.city")).isFalse();
    }

    @Test
    void caminoExplicitoNested()
    {
        FilterableFields fields = FilterableFields.of(
            Nested.class, FilterableModel.of("name", "address.city"));

        assertThat(fields.isFilterable("address.city")).isTrue();
    }

    @Test
    void caminoExplicitoEnModelo()
    {
        FilterableFields fields = FilterableFields.of(ExplicitNestedModel.class);

        assertThat(fields.isFilterable("name")).isTrue();
        assertThat(fields.isFilterable("address.city")).isTrue();
        assertThat(fields.filterableFields()).contains("address.city");
    }

    @Test
    void raizNoImplicaCaminoCompleto()
    {
        FilterableFields fields = FilterableFields.of(Nested.class);

        assertThat(fields.isFilterable("address")).isTrue();
        assertThat(fields.isFilterable("address.city.zip")).isFalse();
        assertThat(fields.isFilterable("address.zip")).isFalse();
    }

    @Test
    void noAbrirTodoNested()
    {
        FilterableFields fields = FilterableFields.of(Nested.class);

        assertThat(fields.isFilterable("address.city.zip")).isFalse();
        assertThat(fields.isFilterable("address.city.foo")).isFalse();
    }

    @Test
    void tipoAnidadoNoResolubleFallaCerrado()
    {
        FilterableFields fields = FilterableFields.of(Nested.class);

        assertThat(fields.isFilterable("address.city.city")).isFalse();
        assertThat(fields.isFilterable("name.foo")).isFalse();
    }

    @Test
    void cicloNestedProtegido()
    {
        FilterableFields fields = FilterableFields.of(NestedCycle.class);

        // no cuelga; camino finito evaluado; hoja no filtrable => rechaza
        assertThat(fields.isFilterable("next.next.next")).isTrue(); // hoja 'next' filtrable
        assertThat(fields.isFilterable("next.next.next.label")).isTrue();
        assertThat(fields.isFilterable("next.next.nope")).isFalse();
    }

    @Test
    void operadoresCampoHojaNested()
    {
        FilterableFields fields = FilterableFields.of(Nested.class);

        assertThat(fields.allowedOperators("address.city")).isEqualTo(ALL);
    }

    @Test
    void nestedDevuelveFilterableFieldsAnidada()
    {
        FilterableFields fields = FilterableFields.of(Nested.class);

        assertThat(fields.nested("address")).isPresent();
        assertThat(fields.nested("address").orElseThrow().isFilterable("city")).isTrue();
        assertThat(fields.nested("name")).isPresent(); // tipo simple
        assertThat(fields.nested("nope")).isEmpty();
        assertThat(fields.nested("page")).isEmpty();
    }

    // ---------------- FilterableModel hibrido ----------------

    @Test
    void modeloPresenteMandaSobreAnotaciones()
    {
        // modelo presente => manda; @Filterable no amplia
        FilterableModel model = FilterableModel.of("name");
        FilterableFields fields = FilterableFields.of(SimpleBean.class, model);

        assertThat(fields.isFilterable("name")).isTrue();
        assertThat(fields.isFilterable("age")).isFalse(); // @Filterable pero no listado
    }

    @Test
    void modeloPresenteVacioNadaFiltrable()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class, FilterableModel.of());

        assertThat(fields.filterableFields()).isEmpty();
        assertThat(fields.isFilterable("name")).isFalse(); // modelo presente => manda
    }

    @Test
    void filterableModelNoneNadaFiltrable()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class, FilterableModel.none());

        assertThat(fields.filterableFields()).isEmpty();
        assertThat(fields.isFilterable("name")).isFalse();
    }

    @Test
    void noneMasAnotacionesModeloPresenteManda()
    {
        FilterableFields fields = FilterableFields.of(AliasBean.class, FilterableModel.none());

        assertThat(fields.isFilterable("name")).isFalse();
        assertThat(fields.aliases()).isEmpty();
    }

    @Test
    void entidadImplementaFilterableModel()
    {
        FilterableFields fields = FilterableFields.of(EntityWithModel.class);

        assertThat(fields.isModelPresent()).isTrue();
        assertThat(fields.isFilterable("name")).isTrue();
        assertThat(fields.isFilterable("age")).isFalse();
    }

    @Test
    void modeloExplicitoGanaSobreImplementado()
    {
        FilterableFields fields = FilterableFields.of(
            EntityWithModel.class, FilterableModel.of("age"));

        // explicito gana sobre implementado
        assertThat(fields.isFilterable("age")).isTrue();
        assertThat(fields.isFilterable("name")).isFalse();
    }

    @Test
    void modeloExplicitoNullSoloAnotaciones()
    {
        FilterableFields fields = FilterableFields.of(EntityWithModel.class, null);

        // of(entity, null) => solo anotaciones; modelo implementado no se auto-detecta
        assertThat(fields.isModelPresent()).isFalse();
        assertThat(fields.isFilterable("name")).isTrue(); // @Filterable
    }

    @Test
    void allowedOperatorsOverrideModelo()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("name");
            }

            @Override
            public Set<FilterOperator> allowedOperators(String field)
            {
                return EnumSet.of(FilterOperator.EQ);
            }
        };

        FilterableFields fields = FilterableFields.of(SimpleBean.class, model);

        assertThat(fields.allowedOperators("name")).containsExactly(FilterOperator.EQ);
    }

    @Test
    void allowedOperatorsModeloGanaSobreAnotacion()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("age");
            }

            @Override
            public Set<FilterOperator> allowedOperators(String field)
            {
                return EnumSet.of(FilterOperator.GT, FilterOperator.LT);
            }
        };

        FilterableFields fields = FilterableFields.of(PersonRecord.class, model);

        assertThat(fields.allowedOperators("age")).containsExactlyInAnyOrder(FilterOperator.GT, FilterOperator.LT);
    }

    @Test
    void allowedOperatorsModeloNoRestringeUsaAnotacion()
    {
        FilterableModel model = FilterableModel.of("age");
        FilterableFields fields = FilterableFields.of(PersonRecord.class, model);

        // modelo default allOf (no restringir) + @Filterable(operators=EQ) en age
        assertThat(fields.allowedOperators("age")).containsExactly(FilterOperator.EQ);
    }

    @Test
    void aliasesModeloUnidasConAnotaciones()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("name", "other");
            }

            @Override
            public Map<String, String> aliases()
            {
                return Map.of("n", "name");
            }
        };

        FilterableFields fields = FilterableFields.of(AliasBean.class, model);

        assertThat(fields.aliases()).containsEntry("n", "name"); // modelo
        // modelo presente => manda; @Filterable.externalName no amplifica campos,
        // pero alias unido sobre campo filtrable listado
        assertThat(fields.resolveAlias("n")).isEqualTo("name");
        assertThat(fields.isFilterable("n")).isTrue();
    }

    // ---------------- validate(FilterCondition) ----------------

    @Test
    void validateCampoNoFiltrableINVALID_FIELD()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);
        FilterCondition condition = new FilterCondition("secret", FilterOperator.EQ, "x");

        assertThatThrownBy(() -> fields.validate(condition))
            .isInstanceOf(FilterException.class)
            .hasFieldOrPropertyWithValue("code", FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void validateCampoInexistenteINVALID_FIELD()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);
        FilterCondition condition = new FilterCondition("nope", FilterOperator.EQ, "x");

        assertThatThrownBy(() -> fields.validate(condition))
            .isInstanceOf(FilterException.class)
            .hasFieldOrPropertyWithValue("code", FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void validateOperadorNoPermitidoINVALID_OPERATOR()
    {
        FilterableFields fields = FilterableFields.of(PersonRecord.class);
        FilterCondition condition = new FilterCondition("age", FilterOperator.LIKE, "x");

        assertThatThrownBy(() -> fields.validate(condition))
            .isInstanceOf(FilterException.class)
            .hasFieldOrPropertyWithValue("code", FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void validateOKCampoFiltrableOperadorPermitido()
    {
        FilterableFields fields = FilterableFields.of(PersonRecord.class);

        fields.validate(new FilterCondition("name", FilterOperator.EQ, "x"));
        fields.validate(new FilterCondition("age", FilterOperator.EQ, 1));
    }

    @Test
    void validateResuelveAlias()
    {
        FilterableFields fields = FilterableFields.of(AliasBean.class);

        fields.validate(new FilterCondition("nombre", FilterOperator.EQ, "x"));
    }

    @Test
    void validateNested()
    {
        FilterableFields fields = FilterableFields.of(Nested.class);

        fields.validate(new FilterCondition("address.city", FilterOperator.EQ, "x"));

        assertThatThrownBy(() -> fields.validate(new FilterCondition("address.zip", FilterOperator.EQ, "x")))
            .isInstanceOf(FilterException.class)
            .hasFieldOrPropertyWithValue("code", FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void validateOperadorNormalizado()
    {
        FilterableFields fields = FilterableFields.of(PersonRecord.class);

        // FilterOperator ya normalizado por fromToken; EQ-only con EQ ok
        fields.validate(new FilterCondition("age", FilterOperator.fromToken("equals").orElseThrow(), 1));
        fields.validate(new FilterCondition("age", FilterOperator.fromToken("EQ").orElseThrow(), 1));
    }

    @Test
    void validateExplicitNestedPathOperadoresConsistentes()
    {
        // camino explicito a.b sin @Filterable en b, pero b legible
        FilterableModel model = FilterableModel.of("name", "address.city");
        FilterableFields fields = FilterableFields.of(Nested.class, model);

        assertThat(fields.isFilterable("address.city")).isTrue();
        assertThat(fields.allowedOperators("address.city")).isEqualTo(ALL);
        fields.validate(new FilterCondition("address.city", FilterOperator.EQ, "x")); // no lanza
    }

    @Test
    void validateNullConditionRechazado()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThatThrownBy(() -> fields.validate(null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void validateNoEnumeraAllowlistEnMensaje()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);
        FilterCondition condition = new FilterCondition("secret", FilterOperator.EQ, "x");

        assertThatThrownBy(() -> fields.validate(condition))
            .isInstanceOf(FilterException.class)
            .satisfies(ex -> assertThat(ex.getMessage())
                .doesNotContain("age")
                .doesNotContain("name"));
    }

    // ---------------- conflictos => falla cerrado ----------------

    static class ConflictingOperators
    {
        @Filterable(operators = { FilterOperator.EQ })
        String name;

        @Filterable(operators = { FilterOperator.GT })
        public String getName()
        {
            return name;
        }
    }

    static class ConflictingExternalName
    {
        @Filterable(externalName = "a")
        String name;

        @Filterable(externalName = "b")
        public String getName()
        {
            return name;
        }
    }

    @Test
    void conflictoOperatorsEnCampoYGetterFallaCerrado()
    {
        FilterableFields fields = FilterableFields.of(ConflictingOperators.class);

        assertThat(fields.isFilterable("name")).isFalse();
        assertThat(fields.filterableFields()).doesNotContain("name");
    }

    @Test
    void conflictoExternalNameEnCampoYGetterFallaCerrado()
    {
        FilterableFields fields = FilterableFields.of(ConflictingExternalName.class);

        assertThat(fields.isFilterable("name")).isFalse();
        assertThat(fields.aliases()).doesNotContainKeys("a", "b");
    }

    @Test
    void conflictoAliasContraCampoInternoFallaCerrado()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("name", "nick");
            }

            @Override
            public Map<String, String> aliases()
            {
                return Map.of("name", "nick"); // external 'name' colisiona con interno 'name'
            }
        };

        FilterableFields fields = FilterableFields.of(AliasBean.class, model);

        // conflicto alias <-> campo interno => no se abre 'name'
        assertThat(fields.isFilterable("name")).isFalse();
        // 'nick'... aqui no existe member nick; no se abre
        assertThat(fields.isFilterable("nick")).isFalse();
    }

    // ---------------- alias + nested ----------------

    static class Circle
    {
        @Filterable(externalName = "centro", nested = true)
        Address center;
    }

    @Test
    void aliasEnRaizMasRutaNested()
    {
        FilterableFields fields = FilterableFields.of(Circle.class);

        assertThat(fields.resolveAlias("centro")).isEqualTo("center");
        assertThat(fields.isFilterable("center")).isTrue();
        assertThat(fields.isFilterable("center.city")).isTrue(); // nested=true + @Filterable on city
        assertThat(fields.isFilterable("centro.city")).isTrue(); // alias raiz + nested
        assertThat(fields.isFilterable("centro.zip")).isFalse(); // zip no filtrable
    }

    // ---------------- page/size/sort reservados ----------------

    @Test
    void pageSizeSortNoSeAbrenPorAlias()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("name", "page", "size", "sort");
            }

            @Override
            public Map<String, String> aliases()
            {
                return Map.of("page", "name", "size", "name", "sort", "name");
            }
        };

        FilterableFields fields = FilterableFields.of(SimpleBean.class, model);

        assertThat(fields.isFilterable("page")).isFalse();
        assertThat(fields.isFilterable("size")).isFalse();
        assertThat(fields.isFilterable("sort")).isFalse();
        assertThat(fields.filterableFields()).doesNotContain("page", "size", "sort");
        assertThat(fields.resolveAlias("page")).isEqualTo("page"); // no reabre
    }

    // ---------------- inmutabilidad ----------------

    @Test
    void inmutable()
    {
        FilterableFields fields = FilterableFields.of(SimpleBean.class);

        assertThatThrownBy(() -> fields.filterableFields().add("x"))
            .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> fields.aliases().put("x", "y"))
            .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> fields.allowedOperators("name").add(FilterOperator.EQ))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void ofPorClaseDevuelveLaMismaInstanciaCacheada()
    {
        assertThat(FilterableFields.of(SimpleBean.class))
            .isSameAs(FilterableFields.of(SimpleBean.class));
        // el overload con modelo explicito no comparte la instancia cacheada
        assertThat(FilterableFields.of(SimpleBean.class, FilterableModel.of("name")))
            .isNotSameAs(FilterableFields.of(SimpleBean.class));
    }

    @Test
    void copiasDefensivas()
    {
        Set<FilterOperator> ops = FilterableFields.of(SimpleBean.class).allowedOperators("name");

        assertThat(ops).isEqualTo(ALL);
        assertThatThrownBy(() -> ops.add(FilterOperator.NE))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    // ---------------- nomenclatura ----------------

    @Test
    void nombreDeLaClase()
    {
        assertThat(FilterableFields.class.getSimpleName()).isEqualTo("FilterableFields");
        assertThat(FilterableFields.class.getName())
            .isEqualTo("io.github.roony11_1.specification.core.filter.FilterableFields");
    }

    // ---------------- fixtures modelo ----------------

    static class EntityWithModel implements FilterableModel
    {
        @Filterable
        String name;

        @Filterable
        String age;

        @Override
        public Set<String> filterableFields()
        {
            return Set.of("name"); // modelo presente => manda; @Filterable no amplia
        }
    }
}
