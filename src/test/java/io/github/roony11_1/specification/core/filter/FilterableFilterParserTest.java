package io.github.roony11_1.specification.core.filter;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.roony11_1.specification.core.exceptions.FilterErrorCode;
import io.github.roony11_1.specification.core.exceptions.FilterException;
import io.github.roony11_1.specification.core.memory.InMemoryFilter;
import io.github.roony11_1.specification.core.parser.DefaultFilterParser;
import io.github.roony11_1.specification.core.parser.IFilterParser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FilterableFilterParserTest
{
    // ---------------- fixtures ----------------

    record Address(@Filterable String city, String zipCode) {}

    record User(
        @Filterable String name,
        @Filterable(operators = { FilterOperator.EQ }) String email,
        @Filterable(externalName = "login") String username,
        @Filterable(externalName = "correo", operators = { FilterOperator.EQ }) String workEmail,
        @Filterable(nested = true) Address address,
        int age,
        String secret) {}

    static final class PlainModel
    {
        String name;
    }

    record Item(@Filterable String name, @Filterable int qty) {}

    static final class ModelUser implements FilterableModel
    {
        @Filterable String name; // presente, pero el modelo manda
        Address address;
        String secret;

        @Override
        public Set<String> filterableFields()
        {
            return Set.of("name");
        }
    }

    // ---------------- constructores / factoria ----------------

    @Test
    void constructorRequiereFields()
    {
        assertThatThrownBy(() -> new FilterableFilterParser(null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void constructorRequiereBaseParser()
    {
        FilterableFields fields = FilterableFields.of(User.class);

        assertThatThrownBy(() -> new FilterableFilterParser(fields, null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void ofRequiereEntityType()
    {
        assertThatThrownBy(() -> FilterableFilterParser.of(null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void ofEscaneaEntityType()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("name", "Ana"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "Ana"));
    }

    @Test
    void ofEscaneaEntityTypeRechazaNoFiltrable()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("secret", "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    // ---------------- default-deny / INVALID_FIELD ----------------

    @Test
    void defaultDenySinFilterableNiModelo()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(PlainModel.class);

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("name", "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void campoNoDeclaradoRechaza()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("secret", "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void nombreMalEscritoRechaza()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("nmae", "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void campoNoExistenteRechaza()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("nope", "x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void campoNoBlank()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(catchThrowableOfType(() -> parser.parse(null, "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(catchThrowableOfType(() -> parser.parse("", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(catchThrowableOfType(() -> parser.parse("   ", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void mensajeNoEnumeraAllowlist()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("secret", "x"), FilterException.class);

        assertThat(ex.getMessage()).doesNotContain("name").doesNotContain("email").doesNotContain("username");
        assertThat(ex.getDetail()).isEqualTo("Campo no filtrable");
    }

    // ---------------- page / size / sort ----------------

    @Test
    void pageSizeSortNoSonFiltrables()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        for (String reserved : new String[] { "page", "size", "sort" })
        {
            FilterException ex = catchThrowableOfType(
                () -> parser.parse(reserved, "1"), FilterException.class);
            assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        }
    }

    // ---------------- operador no permitido / INVALID_OPERATOR ----------------

    @Test
    void operadorNoPermitidoRechaza()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // email es EQ-only
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("email", "like|x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void eqOnlySinLike()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("email", "a@b.c"))
            .contains(new FilterCondition("email", FilterOperator.EQ, "a@b.c"));

        assertThat(catchThrowableOfType(() -> parser.parse("email", "LIKE|a"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
        assertThat(catchThrowableOfType(() -> parser.parse("email", "ilike|a"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
        assertThat(catchThrowableOfType(() -> parser.parse("email", "gt|a"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void operadorNoPermitidoSobreNombreInternoTrasAlias()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // 'correo' alias de workEmail (EQ-only)
        assertThat(parser.parse("correo", "a@b.c"))
            .contains(new FilterCondition("workEmail", FilterOperator.EQ, "a@b.c"));

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("correo", "neq|a@b.c"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void unariosNoPermitidosSalvoQueEstenEnOperators()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // 'name' admite todos
        assertThat(parser.parse("name", "is_null|"))
            .contains(new FilterCondition("name", FilterOperator.IS_NULL, null));
        assertThat(parser.parse("name", "IS_NOT_NULL|"))
            .contains(new FilterCondition("name", FilterOperator.IS_NOT_NULL, null));

        // 'email' es EQ-only
        assertThat(catchThrowableOfType(() -> parser.parse("email", "is_null|"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
        assertThat(catchThrowableOfType(() -> parser.parse("email", "is_not_null|"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void unariosPermitidosSiEstanDeclarados()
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
                return EnumSet.of(FilterOperator.IS_NULL, FilterOperator.IS_NOT_NULL);
            }
        };

        FilterableFilterParser parser =
            new FilterableFilterParser(FilterableFields.of(User.class, model));

        assertThat(parser.parse("name", "is_null|"))
            .contains(new FilterCondition("name", FilterOperator.IS_NULL, null));
        assertThat(parser.parse("name", "is_not_null|"))
            .contains(new FilterCondition("name", FilterOperator.IS_NOT_NULL, null));
        assertThat(catchThrowableOfType(() -> parser.parse("name", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void betweenDosValoresEnCampoFiltrable()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // 'name' admite todos; usar campo string
        assertThat(parser.parse("name", "between|a|z"))
            .contains(new FilterCondition("name", FilterOperator.BETWEEN, "a", "z"));
        assertThat(parser.parse("name", "between:a,z"))
            .contains(new FilterCondition("name", FilterOperator.BETWEEN, "a", "z"));

        // falta el segundo valor => MISSING_VALUE
        assertThat(catchThrowableOfType(() -> parser.parse("name", "between|a"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void inLista()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("name", "in:a,b,c"))
            .contains(new FilterCondition("name", FilterOperator.IN, "a,b,c"));
        assertThat(parser.parse("name", "IN|a,b"))
            .contains(new FilterCondition("name", FilterOperator.IN, "a,b"));
    }

    // ---------------- normalizacion de operador ----------------

    @Test
    void neqEqualsCaseNormalizado()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("name", "neq|x"))
            .contains(new FilterCondition("name", FilterOperator.NE, "x"));
        assertThat(parser.parse("name", "NEQ|x"))
            .contains(new FilterCondition("name", FilterOperator.NE, "x"));
        assertThat(parser.parse("name", "equals|x"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "x"));
        assertThat(parser.parse("name", "EQUALS|x"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "x"));
        assertThat(parser.parse("name", "eq|x"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "x"));
        assertThat(parser.parse("name", "LIKE|x"))
            .contains(new FilterCondition("name", FilterOperator.LIKE, "x"));
        assertThat(parser.parse("name", "like|x"))
            .contains(new FilterCondition("name", FilterOperator.LIKE, "x"));
    }

    @Test
    void operadorNoPermitidoSobreOperadorNormalizado()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // email EQ-only; 'equals' normaliza a EQ => permitido
        assertThat(parser.parse("email", "equals|a@b.c"))
            .contains(new FilterCondition("email", FilterOperator.EQ, "a@b.c"));

        // 'neq' normaliza a NE => no permitido en EQ-only
        assertThat(catchThrowableOfType(() -> parser.parse("email", "neq|a@b.c"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void operadorDesconocidoPropagaDelBase()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("name", "FOO|x"), FilterException.class);

        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void pipeSintaxisOperadorValor()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("name", "gte|5"))
            .contains(new FilterCondition("name", FilterOperator.GTE, "5"));
        assertThat(parser.parse("name", "LTE|5"))
            .contains(new FilterCondition("name", FilterOperator.LTE, "5"));
    }

    // ---------------- Optional.empty ----------------

    @Test
    void rawNuloVacioNoGeneraCondicion()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("name", null)).isEmpty();
        assertThat(parser.parse("name", "")).isEmpty();
    }

    @Test
    void rawVacioSobreCampoNoFiltrableRechaza()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(catchThrowableOfType(() -> parser.parse("secret", null), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(catchThrowableOfType(() -> parser.parse("secret", ""), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(catchThrowableOfType(() -> parser.parse("nope", ""), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void optionalEmptyNoSaltaCheckDeCampo()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // raw vacio sobre filtrable => empty; sobre no filtrable => INVALID_FIELD
        assertThat(parser.parse("name", "")).isEmpty();
        assertThat(catchThrowableOfType(() -> parser.parse("secret", ""), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    // ---------------- delegacion a base ----------------

    @Test
    void delegaEnBaseDefaultFilterParser()
    {
        FilterableFilterParser parser = new FilterableFilterParser(
            FilterableFields.of(User.class), DefaultFilterParser.withDefaults());

        assertThat(parser.parse("name", "a\\|b")) // pipe escapado
            .contains(new FilterCondition("name", FilterOperator.EQ, "a|b"));
        assertThat(parser.parse("name", "in:1,2,3"))
            .contains(new FilterCondition("name", FilterOperator.IN, "1,2,3"));
    }

    @Test
    void baseCustom()
    {
        IFilterParser base = (field, rawValue) ->
            Optional.of(new FilterCondition(field, FilterOperator.EQ, rawValue.toUpperCase()));

        FilterableFilterParser parser =
            new FilterableFilterParser(FilterableFields.of(User.class), base);

        assertThat(parser.parse("name", "ana"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "ANA"));
    }

    @Test
    void baseCustomRecibeNombreInternoTrasAlias()
    {
        String[] seen = new String[1];
        IFilterParser base = (field, rawValue) ->
        {
            seen[0] = field;
            return Optional.of(new FilterCondition(field, FilterOperator.EQ, rawValue));
        };

        FilterableFilterParser parser =
            new FilterableFilterParser(FilterableFields.of(User.class), base);

        parser.parse("login", "x"); // alias login -> username
        assertThat(seen[0]).isEqualTo("username");
    }

    @Test
    void baseCustomNombreInternoTrasAliasNoAbreNoDeclarado()
    {
        FilterableFilterParser parser = new FilterableFilterParser(
            FilterableFields.of(User.class),
            (field, rawValue) -> Optional.of(new FilterCondition(field, FilterOperator.EQ, rawValue)));

        // alias no abre campo no declarado
        FilterException ex = catchThrowableOfType(
            () -> parser.parse("whatever", "x"), FilterException.class);
        assertThat(ex.getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void baseOptionalEmptyPasa()
    {
        FilterableFilterParser parser = new FilterableFilterParser(
            FilterableFields.of(User.class),
            (field, rawValue) -> Optional.empty());

        assertThat(parser.parse("name", "x")).isEmpty();
    }

    @Test
    void propagaFilterExceptionDelBase()
    {
        FilterException boom = new FilterException(FilterErrorCode.INVALID_VALUE, "name", "boom");

        FilterableFilterParser parser = new FilterableFilterParser(
            FilterableFields.of(User.class),
            (field, rawValue) -> { throw boom; });

        FilterException ex = catchThrowableOfType(
            () -> parser.parse("name", "x"), FilterException.class);

        assertThat(ex).isSameAs(boom);
    }

    @Test
    void propagaInvalidOperatorDelBase()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(catchThrowableOfType(() -> parser.parse("name", "FOO|x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
        assertThat(catchThrowableOfType(() -> parser.parse("name", "|x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    @Test
    void propagaMissingValueDelBase()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(catchThrowableOfType(() -> parser.parse("name", "gt|"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void propagaInvalidArityDelBase()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(catchThrowableOfType(() -> parser.parse("name", "gt|1|2"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_ARITY);
        assertThat(catchThrowableOfType(() -> parser.parse("name", "between|1"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.MISSING_VALUE);
    }

    @Test
    void propagaInvalidCollectionDelBase()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // IN con elemento vacio => INVALID_COLLECTION (antes del check de operador permitido)
        assertThat(catchThrowableOfType(() -> parser.parse("name", "in:1,,2"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_COLLECTION);
    }

    // ---------------- campo emitido interno ----------------

    @Test
    void campoEmitidoEsInterno()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("name", "x").orElseThrow().getField()).isEqualTo("name");
        assertThat(parser.parse("login", "x").orElseThrow().getField()).isEqualTo("username");
        assertThat(parser.parse("correo", "a@b.c").orElseThrow().getField()).isEqualTo("workEmail");
    }

    @Test
    void reescribeFieldInternoSobreBaseCustom()
    {
        FilterableFilterParser parser = new FilterableFilterParser(
            FilterableFields.of(User.class),
            (field, rawValue) -> Optional.of(new FilterCondition("WRONG", FilterOperator.EQ, rawValue)));

        // base custom emite campo distinto; se reescribe field=interno
        assertThat(parser.parse("name", "x").orElseThrow().getField()).isEqualTo("name");
        assertThat(parser.parse("login", "x").orElseThrow().getField()).isEqualTo("username");
    }

    // ---------------- alias ----------------

    @Test
    void aliasExternalName()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("login", "jdoe"))
            .contains(new FilterCondition("username", FilterOperator.EQ, "jdoe"));
        assertThat(parser.parse("correo", "a@b.c"))
            .contains(new FilterCondition("workEmail", FilterOperator.EQ, "a@b.c"));
    }

    @Test
    void aliasNoAbreCampoNoDeclarado()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("name");
            }

            @Override
            public Map<String, String> aliases()
            {
                return Map.of("x", "secret", "n", "name");
            }
        };

        FilterableFilterParser parser =
            new FilterableFilterParser(FilterableFields.of(User.class, model));

        // 'n' alias de name (filtrable) => ok; 'x' alias de secret (no filtrable) => rechaza
        assertThat(parser.parse("n", "Ana"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "Ana"));
        assertThat(catchThrowableOfType(() -> parser.parse("x", "y"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void filterableModelAliases()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("name");
            }

            @Override
            public Map<String, String> aliases()
            {
                return Map.of("nombre", "name");
            }
        };

        FilterableFilterParser parser =
            new FilterableFilterParser(FilterableFields.of(PlainModel.class, model));

        assertThat(parser.parse("nombre", "Ana"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "Ana"));
    }

    // ---------------- FilterableModel hibrido ----------------

    @Test
    void filterableModelPresenteManda()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(ModelUser.class);

        // 'name' en filterableFields => filtrable; @Filterable no amplifica
        assertThat(parser.parse("name", "Ana"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "Ana"));

        // secret no declarado => rechaza
        assertThat(catchThrowableOfType(() -> parser.parse("secret", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void filterableModelNone()
    {
        FilterableFilterParser parser = new FilterableFilterParser(
            FilterableFields.of(User.class, FilterableModel.none()));

        assertThat(catchThrowableOfType(() -> parser.parse("name", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void filterableModelOf()
    {
        FilterableFilterParser parser = new FilterableFilterParser(
            FilterableFields.of(User.class, FilterableModel.of("name")));

        assertThat(parser.parse("name", "x"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "x"));
        assertThat(catchThrowableOfType(() -> parser.parse("email", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void allowedOperatorsOverrideDelModelo()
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
                return EnumSet.of(FilterOperator.GT, FilterOperator.LT);
            }
        };

        FilterableFilterParser parser =
            new FilterableFilterParser(FilterableFields.of(User.class, model));

        assertThat(parser.parse("name", "gt|1"))
            .contains(new FilterCondition("name", FilterOperator.GT, "1"));
        assertThat(catchThrowableOfType(() -> parser.parse("name", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_OPERATOR);
    }

    // ---------------- nested a.b ----------------

    @Test
    void nestedAB()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("address.city", "Madrid"))
            .contains(new FilterCondition("address.city", FilterOperator.EQ, "Madrid"));
    }

    @Test
    void filterableEnANoImplicaAB()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        // 'name' filtrable no implica 'name.x'; 'address.zipCode' no filtrable en nested
        assertThat(catchThrowableOfType(() -> parser.parse("name.x", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(catchThrowableOfType(() -> parser.parse("address.zipCode", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
    }

    @Test
    void nestedOperadoresDelCampoHoja()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(User.class);

        assertThat(parser.parse("address.city", "gt|a"))
            .contains(new FilterCondition("address.city", FilterOperator.GT, "a"));
    }

    @Test
    void nestedCaminoExplicito()
    {
        FilterableModel model = new FilterableModel()
        {
            @Override
            public Set<String> filterableFields()
            {
                return Set.of("address.zipCode");
            }
        };

        FilterableFilterParser parser =
            new FilterableFilterParser(FilterableFields.of(User.class, model));

        assertThat(parser.parse("address.zipCode", "12345"))
            .contains(new FilterCondition("address.zipCode", FilterOperator.EQ, "12345"));
    }

    // ---------------- integracion FilterConditions / InMemoryFilter ----------------

    @Test
    void integracionConFilterConditionsEInMemoryFilter()
    {
        FilterableFilterParser parser = FilterableFilterParser.of(Item.class);

        FilterConditions conditions = new FilterConditions();
        parser.parse("name", "x").ifPresent(conditions::add);
        parser.parse("qty", "gt|1").ifPresent(conditions::add);

        assertThat(conditions.size()).isEqualTo(2);
        assertThat(conditions.stream().allMatch(c -> c.getField().equals("name") || c.getField().equals("qty")))
            .isTrue();

        List<Item> items = List.of(
            new Item("x", 5),
            new Item("x", 0),
            new Item("y", 5));

        List<Item> filtered = new InMemoryFilter().filter(items, conditions);

        assertThat(filtered).containsExactly(new Item("x", 5));
    }

    // ---------------- opt-in / no breaking ----------------

    @Test
    void noReemplazaDefaultFilterParser()
    {
        DefaultFilterParser base = DefaultFilterParser.withDefaults();

        // sin allowlist, DefaultFilterParser permite todo (comportamiento actual intacto)
        assertThat(base.parse("cualquierCampo", "x"))
            .contains(new FilterCondition("cualquierCampo", FilterOperator.EQ, "x"));
    }

    @Test
    void sinFilterableNadaFiltrablePeroDefaultFilterParserSigueFuncionando()
    {
        FilterableFilterParser restricted = FilterableFilterParser.of(PlainModel.class);
        DefaultFilterParser open = DefaultFilterParser.withDefaults();

        assertThat(catchThrowableOfType(() -> restricted.parse("name", "x"), FilterException.class)
            .getCode()).isEqualTo(FilterErrorCode.INVALID_FIELD);
        assertThat(open.parse("name", "x"))
            .contains(new FilterCondition("name", FilterOperator.EQ, "x"));
    }
}
