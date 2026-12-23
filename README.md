# roony-specification-core

Motor y modelo base para la construcción de filtros dinámicos.

`roony-specification-core` define una representación independiente de framework para expresar condiciones de filtrado y operadores, permitiendo que estas condiciones sean posteriormente adaptadas a distintas tecnologías de persistencia.

```text
FilterConditions
       │
       ├───────────────┐
       ▼               ▼
    JPA / Criteria   Otros adaptadores
       │
       ▼
   Predicate
```

El módulo no depende de Spring y está diseñado para servir como núcleo de la familia `roony-specification`.

## ¿Qué problema resuelve?

Los filtros dinámicos suelen terminar acoplados directamente a la tecnología utilizada para consultar los datos.

Por ejemplo, una API puede recibir:

```text
GET /productos?estado=ACTIVO&precio=gte|100
```

pero la interpretación de esos parámetros no debería depender directamente de Spring Data, JPA o de una implementación concreta de persistencia.

Este módulo separa ambas responsabilidades:

```text
Entrada externa
      │
      ▼
Condiciones de filtrado
      │
      ▼
roony-specification-core
      │
      ▼
Adaptador de persistencia
```

De esta forma, el core define **qué significa un filtro**, mientras que los módulos de integración determinan **cómo ejecutarlo**.

## Características

* Modelo independiente para condiciones de filtrado.
* Operadores de comparación y filtrado.
* Soporte para filtros de uno o múltiples valores.
* Soporte para propiedades anidadas.
* Conversión de valores a tipos Java.
* Validación de sintaxis y valores.
* Excepciones específicas mediante `FilterException`.
* Parser y conversor extensibles mediante `IFilterParser` e `IValueConverter`.
* Builder abstracto con capa fluida de alto nivel (`equalTo`, `iLike`, `between`, `withWhen`) y allowlist opcional con política `STRICT`/`OPEN` (`@Filterable`, `@NotFilterable`, `@FilterMode`, `policy(...)`); la clase de entidad se pasa directa al constructor del builder.
* `@NotFilterable` gana siempre en ambas políticas, incluso si el mismo campo tiene `@Filterable`.
* Ejecutor de referencia en memoria (`InMemoryFilter`) para pruebas y prototipos.
* Sin dependencia de Spring.
* Diseñado para ser utilizado por diferentes adaptadores de persistencia.

## Instalación

### Maven

```xml
<dependency>
    <groupId>io.github.roony11-1</groupId>
    <artifactId>roony-specification-core</artifactId>
    <version>2.4.0</version>
</dependency>
```

Requiere Java 21. El core no tiene dependencias de runtime.

## Uso rápido

Una condición puede representarse a partir de un campo y su valor:

```java
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.parser.DefaultFilterParser;
import io.github.roony11_1.specification.core.parser.IFilterParser;

IFilterParser parser = DefaultFilterParser.withDefaults();

FilterConditions conditions = new FilterConditions();

parser.parse("precio", "gte|100")
        .ifPresent(conditions::add);
```

`parse` devuelve un `Optional<FilterCondition>`: se vacía cuando el valor no representa un filtro (por ejemplo, `null` o cadena vacía).

### Builder fluido (capa de alto nivel)

`AbstractFilterBuilder` (base de todos los adaptadores: `FilterSpecificationBuilder`, `JpaPredicateBuilder`, `R2dbcCriteriaBuilder`) permite construir los filtros **directamente sobre el builder**, sin instanciar `FilterCondition` a mano. `withCondition(...)` sigue existiendo y es completamente compatible.

```java
var builder = new R2dbcCriteriaBuilder(new FilterConditions(), Producto.class)
        .policy(FilterPolicy.STRICT)           // opcional: override puntual (STRICT por defecto)
        .equalTo("estado", "PUBLICADO")        // capa de alto nivel
        .greaterThan("stock", 0)
        .withWhen(nombre, (b, value) -> b.iLike("nombre", value))
        .withWhen(precioMin != null && precioMax != null,
                b -> b.between("precio", precioMin, precioMax));

Criteria criteria = builder.build();
```

La clase de entidad se pasa **directa al constructor del builder** (o a la factoría de Spring: `factory.create(Producto.class)`, `FilterSpecificationBuilder.builder(Producto.class)`). Con esa clase el builder aplica la allowlist automáticamente: `@FilterMode` del modelo o, si no hay, `FilterPolicy.STRICT` (default-deny).

Métodos de la capa de alto nivel (todos devuelven el mismo builder):

| Método | Operador |
| --- | --- |
| `equalTo(field, value)` | `EQ` |
| `notEqualTo(field, value)` | `NE` |
| `greaterThan(field, value)` | `GT` |
| `greaterThanOrEqualTo(field, value)` | `GTE` |
| `lessThan(field, value)` | `LT` |
| `lessThanOrEqualTo(field, value)` | `LTE` |
| `between(field, min, max)` | `BETWEEN` |
| `in(field, Collection<?>)` / `in(field, Object...)` | `IN` |
| `isNull(field)` / `isNotNull(field)` | `IS_NULL` / `IS_NOT_NULL` |
| `like(field, value)` / `iLike(field, value)` | `LIKE` / `ILIKE` |

Condicionales y allowlist:

- `withWhen(valor, (builder, valor) -> ...)` (compacto, `BiConsumer`): omite `null` y `String` en blanco; `false` y `0` se consideran presentes.
- `withWhen(valor, predicado, (builder, valor) -> ...)` (alto nivel, `BiConsumer`) o `withWhen(valor, predicado, valor -> FilterCondition)` (clásico, `Function`).
- `withWhen(boolean, builder -> ...)` (`Consumer`) o `withWhen(boolean, () -> FilterCondition)` (`Supplier`).
- `withFilterable(FilterableFields)` (allowlist explícita; `null` la limpia) y `policy(FilterPolicy)` (override puntual de la política; `null` vuelve a la resolución normal). Los overloads `withFilterable(Class<?>)` y `withFilterable(Class<?>, FilterableModel)` quedan **deprecados** (`@Deprecated(forRemoval = true)`) y siguen funcionando igual durante la minor: la clase de entidad debe pasarse al constructor del builder o a la factoría.
- Precedencia de la política: override del builder (`policy(...)`) > `@FilterMode` del modelo > propiedad global del adaptador (en Spring `roony.specification.filter-policy`) > default `FilterPolicy.STRICT` declarado en `AbstractFilterBuilder`.

### Ejemplo con una lista

Supongamos un objeto de dominio con tres campos:

```java
public record Producto(String nombre, Integer precio, String estado) {}
```

Se puede construir una lista de condiciones y aplicarla sobre una lista de objetos:

```java
import java.util.List;

import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.memory.InMemoryFilter;
import io.github.roony11_1.specification.core.parser.DefaultFilterParser;
import io.github.roony11_1.specification.core.parser.IFilterParser;

List<Producto> productos = List.of(
        new Producto("Teclado", 120, "ACTIVO"),
        new Producto("Mouse", 80, "INACTIVO"),
        new Producto("Monitor", 300, "ACTIVO")
);

IFilterParser parser = DefaultFilterParser.withDefaults();

List<FilterCondition> filtros = List.of(
        parser.parse("nombre", "like|Teclado").orElseThrow(),
        parser.parse("precio", "gte|100").orElseThrow(),
        parser.parse("estado", "eq|ACTIVO").orElseThrow()
);

FilterConditions conditions = new FilterConditions(filtros);

List<Producto> filtrados = new InMemoryFilter().filter(productos, conditions);
// [Producto[nombre=Teclado, precio=120, estado=ACTIVO]]
```

Las condiciones pueden posteriormente ser entregadas a un adaptador de persistencia:

```text
FilterConditions
      │
      ▼
Adaptador
      │
      ▼
Consulta
```

El core no necesita conocer si la consulta será ejecutada mediante Spring Data JPA, Jakarta Criteria, Hibernate u otra implementación.

## Sintaxis de filtros

Los filtros pueden representar una igualdad simple:

```text
nombre=Juan
```

que conceptualmente corresponde a:

```text
nombre EQ Juan
```

También pueden utilizar operadores explícitos:

```text
precio=gt|1000
estado=neq|INACTIVO
email=like|@gmail.com
nombre=ilike|juan
precio=gte|18
precio=lt|30
precio=lte|30
```

Los operadores pueden escribirse en mayúsculas o minúsculas.

### Operadores multi-valor

Algunos operadores trabajan con múltiples valores:

```text
estado=in:ACTIVO,INACTIVO
precio=between:100,1000
```

que representan:

```text
estado IN (ACTIVO, INACTIVO)
precio BETWEEN 100 AND 1000
```

Si un valor contiene `|` como parte de su contenido y no como separador de operador, debe escaparse con una barra invertida:

```text
nombre=like|A\|B
```

representa el valor `A|B`. Para incluir una barra invertida literal se escribe `\\`.

En query parameters reales la barra invertida viaja codificada (`%5C`), pero el parser siempre interpreta el escape con `\`, no con `%7C`.

## Operadores

Los operadores disponibles se representan mediante `FilterOperator`:

| Operador      | Descripción                                     |
| ------------- | ----------------------------------------------- |
| `EQ`          | Igualdad                                        |
| `NE`          | Diferente                                       |
| `LIKE`        | Coincidencia de texto                           |
| `ILIKE`       | Coincidencia de texto sin distinguir mayúsculas |
| `GT`          | Mayor que                                       |
| `GTE`         | Mayor o igual                                   |
| `LT`          | Menor que                                       |
| `LTE`         | Menor o igual                                   |
| `IN`          | Pertenencia a una colección                     |
| `BETWEEN`     | Rango de valores                                |
| `IS_NULL`     | Valor nulo                                      |
| `IS_NOT_NULL` | Valor no nulo                                   |

Los operadores también definen las características de los valores que requieren.

Por ejemplo:

```text
IS_NULL
IS_NOT_NULL
```

son operadores unarios y no requieren un valor. En la sintaxis del core se escriben con el separador `|` y sin contenido detrás:

```text
activo=is_null|
activo=is_not_null|
```

El `|` es obligatorio: `activo=is_null` (sin separador) se interpreta como igualdad con el texto `is_null`.

Mientras que:

```text
BETWEEN
```

requiere dos valores.

## Contrato entre adaptadores

La misma `FilterExpression` debe significar lo mismo en memoria, JPA y R2DBC, salvo las limitaciones explícitas de cada destino:

| Aspecto | En memoria | JPA | R2DBC |
| :--- | :--- | :--- | :--- |
| Operadores `EQ`…`LTE`, `IN`, `BETWEEN`, `IS_NULL`, `IS_NOT_NULL` | Sí | Sí | Sí |
| `AND` / `OR` / `NOT` con hojas | Sí (3VL) | Sí (3VL vía `cb.and/or/not`) | Sí (con reescritura de la negación) |
| `AND` vacío | `true` | `cb.conjunction()` | `Criteria.empty()` |
| `OR` vacío | `false` | `cb.disjunction()` | **No representable**: `Criteria` no tiene literal falso independiente de una columna; debe rechazarse con `UNSUPPORTED_EXPRESSION` |
| Campo anidado `a.b` | Sí (lectura por reflexión) | Sí (`PathResolver` por puntos, implica join) | **No**: se rechaza con `INVALID_FIELD`; usar un campo plano o un alias |
| `LIKE` / `ILIKE` | Contiene (literal) | Contiene (`%...%` + `lower` en `ILIKE`) | Contiene (`%...%` + `ignoreCase(true)` en `ILIKE`) |
| Allowlist (`FilterableFields`) | `validate`/`validateExpression` | Clase de entidad en el constructor del builder (o `withFilterable(FilterableFields)`); política `policy(...)`/`@FilterMode` | Debe validarse con la misma clase/allowlist del builder abstracto |

Notas:

- `LIKE`/`ILIKE` significan **“contiene”**, no un patrón SQL `LIKE` aportado por el usuario. Los comodines (`%`, `_`) del valor no se escapan en los adaptadores SQL actuales.
- La sintaxis textual canónica del core es con pipe (`precio=gte|100`, `id=IN|1,2`, `precio=BETWEEN|1|9`). Las formas `in:`/`between:` se conservan por compatibilidad con `roony-specification-query-params`.

## Combinación lógica: AND, OR, NOT

Una `FilterCondition` individual es una proposición sobre un campo. Varias condiciones se combinan con lógica booleana. Hay dos formas, **aditivas y sin breaking**:

### `FilterConditions` = AND

`FilterConditions` es una lista plana y **siempre** se combina con **AND** (`InMemoryFilter`: una condición que no coincide descarta el elemento). `FilterConditions.toExpression()` lo expone como `FilterExpression.And`. Un `FilterConditions` vacío ⇒ `And` vacío ⇒ **verdadero**. Ver [Ejecución en memoria](#ejecución-en-memoria).

### `FilterExpression`: AND + OR + NOT

Para **OR**, **NOT** y agrupación arbitraria, `io.github.roony11_1.specification.core.filter.FilterExpression` es un árbol inmutable. Con **AND + OR + NOT** se pueden construir **proposiciones** (lógica proposicional completa).

```java
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterExpression;
import io.github.roony11_1.specification.core.filter.FilterOperator;

FilterExpression activo = FilterExpression.condition(
        new FilterCondition("estado", FilterOperator.EQ, "ACTIVO"));
FilterExpression barato = FilterExpression.condition(
        new FilterCondition("precio", FilterOperator.LT, "100"));
FilterExpression teclado = FilterExpression.condition(
        new FilterCondition("nombre", FilterOperator.LIKE, "Teclado"));

// (activo OR barato) AND NOT teclado
FilterExpression expr = FilterExpression.and(
        FilterExpression.or(activo, barato),
        FilterExpression.not(teclado));

// ejecutar en memoria:
List<Producto> filtrados = new InMemoryFilter().filter(productos, expr);
```

**Operadores lógicos** (no son `FilterOperator`; no se añaden a la enumeración por campo):

| Construcción | Significado |
| ------------ | ----------- |
| `FilterExpression.condition(c)` / `of(c)` | hoja `FilterCondition` |
| `FilterExpression.and(a, b, …)` / `and(lista)` | **AND**; sin hijas ⇒ **verdadero** |
| `FilterExpression.or(a, b, …)` / `or(lista)` | **OR**; sin hijas ⇒ **falso** |
| `FilterExpression.not(x)` | **NOT**; niega una subexpresión |

Tipo `sealed` con variantes `Condition`, `And`, `Or`, `Not`; inmutable (copias defensivas, sin `null`). `FilterOperator` (`EQ`, `NE`, `LIKE`, …) sigue siendo el operador **por campo** y no cambia.

**Semántica (SQL 3VL / trivalente, igual que `InMemoryFilter`, JPA y R2DBC):**

* Una condición sobre un campo ausente/`null` es **`UNKNOWN`** (salvo `IS_NULL` / `IS_NOT_NULL`, que son `TRUE`/`FALSE`); `NOT UNKNOWN = UNKNOWN`; `UNKNOWN AND FALSE = FALSE`; `UNKNOWN OR TRUE = TRUE`. Como en un `WHERE` de SQL solo se conserva lo que es **`TRUE`**: la misma expresión selecciona las mismas filas en memoria que en base de datos. Para incluir filas con `null` tras una negación hay que escribirlo explícitamente, p. ej. `a OR a IS NULL`.
* `AND`/`OR` aplican las tablas de Kleene con atajo cuando el resultado ya está decidido (`FALSE` en AND, `TRUE` en OR); **no** afecta a la validación (ver allowlist).
* `AND[] = TRUE`, `OR[] = FALSE`, `NOT(AND[]) = FALSE`, `NOT(OR[]) = TRUE`.
* `NOT(a AND b) = NOT a OR NOT b`; `NOT(a OR b) = NOT a AND NOT b`; `NOT NOT a = a`.

**Sin XOR.** `XOR` no es primitivo; con AND + OR + NOT se expresa: `a XOR b = (a AND NOT b) OR (NOT a AND b)`. No se añade a `FilterOperator` ni a `FilterExpression`, y los adaptadores no necesitan traducirlo. Si tu backend tiene `XOR` nativo, es una optimización aguas abajo, no parte del core.

**Allowlist (`FilterableFields`):** la combinación lógica **no abre** campos ni operadores. `FilterableFields.validateExpression(FilterExpression)` recorre **todo el árbol** y aplica `validate(FilterCondition)` (mismo **default-deny**, alias, operadores por campo, `INVALID_FIELD`/`INVALID_OPERATOR`, sin enumerar la allowlist) a **cada hoja**, independientemente de short-circuit; `AND`/`OR` vacíos no requieren campos. `InMemoryFilter.filter(items, expr, filterableFields)` re-aplica esa validación antes de evaluar. `FilterableFilterParser` sigue produciendo hojas `FilterCondition`; la combinación se hace **encima**. **No es control de acceso BD.** `validate(FilterCondition)` (nombre original) queda intacto.

**Persistencia:** este core no ejecuta SQL; los adaptadores (p. ej. `roony-specification-jpa`) reciben un `FilterExpression`/`FilterConditions`. Una `And`→`CriteriaBuilder.and`, `Or`→`or`, `Not`→`not`, hoja→predicado por campo. Nada en el core depende de JPA/Spring. (Si usas `roony-specification-jpa`, su soporte de `FilterExpression` es independiente de este módulo.) Solo se añade en `roony-specification-core`; `roony-specification-query-params` expone sintaxis para construirlo (ver su README). **Aditivo, sin breaking; sin nueva dependencia; sin nueva `FilterErrorCode`.**

## Conversión de tipos

Los valores provenientes de entradas externas suelen representarse inicialmente como `String`.

`IValueConverter` define la conversión al tipo Java correspondiente y `DefaultValueConverter` es la implementación por defecto:

```java
import java.util.List;

import io.github.roony11_1.specification.core.converter.DefaultValueConverter;
import io.github.roony11_1.specification.core.converter.IValueConverter;

IValueConverter converter = new DefaultValueConverter();

Object precio = converter.convert(Integer.class, "100");        // 100
List<Object> ids = converter.convertList(Long.class, "1,2,3");  // [1, 2, 3]
```

Entre los tipos soportados se encuentran:

* `Integer` / `int`
* `Long` / `long`
* `Short` / `short`
* `Byte` / `byte`
* `Double` / `double`
* `Float` / `float`
* `BigDecimal`
* `BigInteger`
* `Boolean` / `boolean`
* `Character` / `char`
* `Enum`
* `LocalDate`
* `LocalDateTime`
* `LocalTime`
* `Instant`
* `OffsetDateTime`
* `UUID`
* `String`

Las fechas y horas utilizan formatos compatibles con ISO-8601.

Cuando un valor no puede convertirse correctamente, se genera un `FilterException` con información sobre el error.

El conversor es extensible: `DefaultValueConverter(List<IValueParser>)` permite registrar parsers propios para tipos adicionales.

### Valores ya tipados

`IValueConverter` tiene además dos métodos por defecto para valores construidos en código Java (no provenientes de texto):

```java
IValueConverter converter = new DefaultValueConverter();

converter.convertValue(Integer.class, 100);            // 100 (Integer, sin pasar por String)
converter.convertValue(Long.class, 100);               // 100L (convierte entre tipos numericos)
converter.convertValue(Integer.class, "100");          // 100 (texto, como convert(...))
converter.convertList(Long.class, List.of(1L, 2L));    // [1, 2] (Collection tipada)
converter.convertList(Integer.class, "1,2,3");         // [1, 2, 3] (texto, como antes)
```

Si el valor ya es una instancia del tipo destino se devuelve tal cual; si no, se convierte desde su representación textual. Esto aplica igual en `InMemoryFilter`, JPA y R2DBC: un `FilterCondition` puede guardar `Integer`, `Enum`, `LocalDate`, una `Collection` para `IN`, etc., y cada adaptador lo convierte al tipo del campo sin romper con `Collection.toString()`. Una implementación propia de `IValueConverter` que solo implemente `convert`/`convertList(String)` hereda este comportamiento.

## Campos anidados

Las condiciones pueden utilizar rutas de propiedades mediante notación con puntos.

Por ejemplo:

```text
direccion.ciudad=Monterrey
```

representa conceptualmente:

```text
direccion.ciudad EQ "Monterrey"
```

Esto permite expresar filtros sobre propiedades pertenecientes a estructuras o relaciones anidadas.

## Aliases

`DefaultFilterParser` no resuelve aliases: recibe el nombre de campo ya resuelto por la capa de entrada.

La traducción de aliases pertenece a `roony-specification-query-params` (`QueryParamsFilterParser.parse(params, aliases)`).

Con la allowlist de campos filtrables (ver [Campos filtrables (allowlist)](#campos-filtrables-allowlist)), el core **sí** resuelve alias propios del modelo: `@Filterable(externalName)` y `FilterableModel.aliases()` (external → internal), encadenados con los `aliases` de query-params (query-params primero; luego `FilterableFields`). El check de la allowlist se hace siempre sobre el **nombre interno tras alias**; un alias **no abre** un campo no declarado; conflicto alias↔campo interno ⇒ falla cerrado. `page`/`size`/`sort` no son campos y no se reabren por alias.

## Campos filtrables (allowlist)

Permite que un modelo declare **qué campos se pueden filtrar** (y con qué operadores) y que **`roony-specification-core` rechace** cualquier `FilterCondition` sobre un campo no declarado. Por defecto la política es **`STRICT` (default-deny / seguridad):** si el modelo no declara nada (ni anotación ni clase de config), **no es filtrable**. La política **`OPEN`** es opcional y permite todos los campos legibles salvo los marcados con **`@NotFilterable`**.

Es **opt-in** y **aditivo**: `DefaultFilterParser` por defecto **no** se restringe (las firmas actuales permiten todo), **`IFilterSyntax` no sirve** para restringir, no hay nueva dependencia ni nueva enumeración de error (se reutilizan `FilterException`, `FilterErrorCode`, `FilterCondition`, `FilterOperator`), no se enumera al cliente la allowlist. **El rechazo ocurre en `core`, no en query-params ni Spring.**

### Políticas de filtrado (`FilterPolicy`, `@FilterMode`, `@NotFilterable`)

| Elemento | Paquete | Descripción |
| --- | --- | --- |
| `FilterPolicy` | `io.github.roony11_1.specification.core.filter` | Enum `STRICT` (solo campos con `@Filterable`/`FilterableModel`) y `OPEN` (todos los campos legibles salvo `@NotFilterable`). |
| `@FilterMode(FilterPolicy)` | `io.github.roony11_1.specification.core.filter` | Anotación de tipo (`@Target(TYPE)`, runtime); declara la política por defecto del modelo. Default `STRICT`. |
| `@NotFilterable` | `io.github.roony11_1.specification.core.filter` | Sobre `FIELD`, `METHOD` o `RECORD_COMPONENT`; excluye el campo en **ambas** políticas. **Gana siempre**, aunque el mismo miembro también tenga `@Filterable`. |
| `policy(FilterPolicy)` | `AbstractFilterBuilder` | Override puntual del builder; `null` limpia el override. |

Precedencia de resolución de la política:

1. Override explícito del builder: `builder.policy(FilterPolicy)`.
2. `@FilterMode` en el modelo (o su jerarquía).
3. Propiedad global del adaptador (en Spring: `roony.specification.filter-policy`).
4. Default `FilterPolicy.STRICT` declarado directamente en `AbstractFilterBuilder`.

La clase de entidad se pasa **directa al constructor** del builder/factoría (`new JpaPredicateBuilder(Producto.class)`, `factory.create(Producto.class)`, `FilterSpecificationBuilder.builder(Producto.class)`), lo que activa la allowlist automáticamente. `withFilterable(Class<?>)` y `withFilterable(Class<?>, FilterableModel)` quedan deprecados (`@Deprecated(forRemoval = true)`) y mantienen su comportamiento durante la minor.

```java
@FilterMode(FilterPolicy.OPEN)
public class Producto
{
    String libre;                          // filtrable en OPEN

    @NotFilterable
    String secreto;                        // rechazado SIEMPRE (INVALID_FIELD)

    @Filterable @NotFilterable
    String ambos;                          // @NotFilterable gana => rechazado

    @Filterable
    String nombre;                         // STRICT: permitido; OPEN: permitido con sus operadores
}

// STRICT (default) + campo sin @Filterable => INVALID_FIELD
new JpaPredicateBuilder(Producto.class).equalTo("libre", "x");

// OPEN permite libre, sigue rechazando secreto y ambos
new JpaPredicateBuilder(Producto.class).policy(FilterPolicy.OPEN).equalTo("libre", "x");

// El override del builder gana sobre @FilterMode y sobre la propiedad global
new JpaPredicateBuilder(Producto.class).policy(FilterPolicy.STRICT).equalTo("libre", "x");
```

### Estrategia híbrida (obligatoria)

1. **`@Filterable` como fuente primaria**: si **no** hay modelo, lo anotado basta.
2. **`FilterableModel` opcional para ajustar/override**: o la entidad implementa `FilterableModel`, o se pasa **explícitamente**. Si hay modelo, **modelo presente ⇒ manda (override)** en `STRICT`: `filterableFields()` define el conjunto filtrable (+ rutas nested explícitas); `@Filterable` se sigue escaneando pero **no amplía** un modelo presente; un modelo **explícito gana** sobre el implementado por la entidad; `FilterableModel.none()` ⇒ **nada filtrable**; `filterableFields()` vacío ⇒ **nada filtrable**. `@NotFilterable` gana siempre, también sobre el modelo.
3. **Resolver con `FilterableFields.of(Class<?>)`** (+ overloads `of(Class<?>, FilterableModel)` y `of(Class<?>, FilterableModel, FilterPolicy)`).

### `@Filterable` vs `FilterableModel`

| | `@Filterable` | `FilterableModel` |
| --- | --- | --- |
| Forma | Anotación sobre campo/getter/record-component | Interfaz por modelo |
| Paquete | `io.github.roony11_1.specification.core.filter` | `io.github.roony11_1.specification.core.filter` |
| Fuente | **Primaria**; basta si no hay modelo | **Opcional**; si hay modelo, **manda (override)** |
| Campos | `@Filterable` en `FIELD`, `METHOD`, `RECORD_COMPONENT` | `Set<String> filterableFields()` (nombres internos + rutas nested explícitas; vacío = nada filtrable) |
| Operadores por campo | `operators()` (vacío = todos) | `default Set<FilterOperator> allowedOperators(String field)` (`EnumSet.allOf` = no restringir extra; si no es "no restringir", gana sobre la anotación) |
| Alias | `externalName()` (vacío = nombre del campo) | `default Map<String,String> aliases()` (external → internal; se une con `@Filterable(externalName)`) |
| Nested | `nested()` (`a.b`; `false` por defecto) | Ruta explícita `a.b` en `filterableFields()` |
| Factories | — | `FilterableModel.none()`; `FilterableModel.of(String... fields)` (allowlist simple; sin alias; todos los operadores; `null`/vacío = nada) |
| Spring | No requiere Spring | Interface pura; sin Spring; sin nueva dependencia |

`@Filterable` se escanea por reflexión sin Spring: records + componentes de record; getters `getX()`/`isX()`; campos; **herencia** (superclases; interfaces si aplica; el escaneo de jerarquía no requiere `@Inherited`); **`transient` no filtrable**; `static` no filtrable; miembros sintéticos ignorados; no se requiere `public` (`setAccessible`, como `InMemoryFilter`); `@Filterable` en campo no legible ⇒ **falla cerrado**; `@Filterable` en getter y en campo del mismo nombre se fusionan; conflicto de `operators`/`externalName`/`nested` en ambos ⇒ **falla cerrado**. Nombre mal escrito o desconocido ⇒ no filtrable (`INVALID_FIELD`); no se abre campo inexistente. **No confundir con Hibernate `@Filter`/`@FilterDef`** (inyecta `WHERE` en SQL; no es seguridad; core no depende de Hibernate); **Spring `@Filterable` no existe**.

### `FilterableFields`

Conjunto **inmutable** de campos filtrables de un modelo (copias defensivas; sin Spring):

```java
FilterableFields fields = FilterableFields.of(Producto.class);              // @Filterable scan; modelo implementado detectado; politica de @FilterMode o STRICT
FilterableFields fields2 = FilterableFields.of(Producto.class, model);      // explícito; model == null => solo anotaciones; gana sobre el implementado
FilterableFields fields3 = FilterableFields.of(Producto.class, model, FilterPolicy.OPEN); // política explícita
FilterableFields abiertos = FilterableFields.of(Producto.class).withPolicy(FilterPolicy.OPEN); // vista equivalente con otra política
```

* `static FilterableFields of(Class<?> entity)`; `static FilterableFields of(Class<?> entity, FilterableModel model)`; `static FilterableFields of(Class<?> entity, FilterableModel model, FilterPolicy policy)`; `Objects.requireNonNull(entity)`.
* `FilterPolicy policy()` / `FilterableFields withPolicy(FilterPolicy policy)` (vista equivalente; `null` ⇒ `STRICT`); `static FilterPolicy policyFromAnnotation(Class<?>)`.
* `boolean isFilterable(String field)` — resuelve alias; nombre interno; **default-deny**; nested `a.b`; reservados no; conflictos no; tipo no resoluble no; protección contra ciclos.
* `Set<FilterOperator> allowedOperators(String field)` — operadores permitidos; vacío = nada permitido (campo no filtrable); conjunto completo = sin restricción extra; operadores del **campo hoja** en nested; copia inmutable.
* `Map<String, String> aliases()` — external → internal; unido; sin duplicar; reservados excluidos; copia inmutable.
* `Set<String> filterableFields()` — nombres internos + rutas nested explícitas; sin `page`/`size`/`sort`; copia inmutable.
* `void validate(FilterCondition condition)` — `NullPointerException` si `condition == null`; `FilterException` `INVALID_FIELD` si el campo no es filtrable; `INVALID_OPERATOR` si el operador no está permitido; resuelve alias; chequea nombre interno; sin enumerar la allowlist.
* `void validateExpression(FilterExpression expression)` — igual que `validate(FilterCondition)` pero recorre **todo el árbol** (`AND`/`OR`/`NOT`, agrupación, vacíos) y valida **cada hoja**; la combinación lógica **no abre** campos ni operadores; sin enumerar la allowlist. Aditivo; `validate(FilterCondition)` intacto.
* `String resolveAlias(String externalName)` — helper; `null` ⇒ `null`; nombre desconocido se devuelve igual; **no abre** campo no declarado; no se aplica sobre reservados; alias en raíz + ruta nested (`external.a.b` → `internal.a.b`); conflicto falla cerrado.
* `Optional<FilterableFields> nested(String field)` — `FilterableFields` del tipo anidado para `a.b`; vacío si no resoluble o reservado (falla cerrado).
* `Set<String> RESERVED_FIELDS` = `page`, `size`, `sort`; `boolean isModelPresent()`; `String entityType()`.

### `FilterableFilterParser` (`IFilterParser` + `entityType`)

`io.github.roony11_1.specification.core.filter.FilterableFilterParser implements IFilterParser` — `IFilterParser` **no recibe el tipo de entidad** (`parse(String field, String rawValue)`), así que hay que **construir un parser restringido por entidad**:

```java
FilterableFilterParser parser = FilterableFilterParser.of(Producto.class);              // FilterableFields.of + base DefaultFilterParser.withDefaults()
FilterableFilterParser parser2 = new FilterableFilterParser(fields);                    // base DefaultFilterParser.withDefaults()
FilterableFilterParser parser3 = new FilterableFilterParser(fields, baseParser);         // base custom; Objects.requireNonNull
```

* **Opt-in:** no reemplaza `DefaultFilterParser` por defecto; sin cambiar `IFilterParser`/`IFilterSyntax`; no breaking. Rechazo en core.
* `Optional<FilterCondition> parse(String field, String rawValue)`, **orden fijo de chequeos**:
  1. **campo no blank** + **alias→interno** (`INVALID_FIELD`);
  2. `!isFilterable(interno)` → **`FilterException(INVALID_FIELD, field, "Campo no filtrable")`** (default-deny; nombre interno tras alias; alias no abre; `page`/`size`/`sort`; conflicto; no resoluble);
  3. raw `null`/`""` → **`Optional.empty()`** sin crear condición (**no salta el check de campo**);
  4. **delegar en base** `base.parse(interno, rawValue)`; propaga `FilterException` del base (`INVALID_OPERATOR`, `MISSING_VALUE`, `INVALID_ARITY`, `INVALID_VALUE`, `INVALID_COLLECTION`, `UNSUPPORTED_TYPE`…); base `Optional.empty` pasa;
  5. `condition.getOperator() ∉ allowedOperators(interno)` → **`FilterException(INVALID_OPERATOR, field, …)`** (sobre `FilterCondition.getOperator()` ya normalizado);
  6. **reescribir `field` = interno**;
  7. `Optional` resultado (`empty` pasa; `ifPresent(conditions::add)`).
* `FilterCondition` valida **aridad** (`INVALID_ARITY`, `MISSING_VALUE`); **operador no permitido** ⇒ `INVALID_OPERATOR`; `INVALID_COLLECTION`, `INVALID_VALUE` y la **aplicabilidad al tipo** (`UNSUPPORTED_TYPE`…) siguen aguas abajo (conversión, adaptador).
* **`FilterErrorCode` reutilizado**; no nueva enumeración de error; no enumerar la allowlist en el mensaje; mensaje estable `"Campo no filtrable"`.
* En **query-params**, los overloads aditivos `parse(params, entityType[, aliases[, baseParser]])` construyen `FilterableFilterParser` por entidad (`FilterableFields.of(entityType)`); `entityType null` → `NullPointerException`; `baseParser` = base para sintaxis/valores, la **allowlist se aplica encima**; ver `roony-specification-query-params`.

### Operadores por campo

* `@Filterable(operators = …)` / `FilterableModel.allowedOperators(field)`; **vacío = todos los operadores** (no solo los aplicables); EQ-only sin `LIKE`; unarios `IS_NULL`/`IS_NOT_NULL` **a conciencia**; `BETWEEN` dos valores; `IN` lista.
* Check sobre **`FilterCondition.getOperator()` ya normalizado** (`FilterOperator.fromToken`, case-insensitive; alias `neq`→`NE`, `equals`→`EQ`; `operador` se normaliza); **no** sobre el token crudo; operador **desconocido** falla (`INVALID_OPERATOR`); operador conocido-pero-**no permitido** falla (`INVALID_OPERATOR`); aridad sigue validándose después.
* Merge: si hay modelo y su `allowedOperators(F)` no es "no restringir", **gana**; si no, `@Filterable.operators` en `F`; default modelo `EnumSet.allOf(FilterOperator.class)`; vacío = todos.
* `FilterOperator` no conoce el tipo del campo: la allowlist restringe **qué operadores se permiten**; la **aplicabilidad al tipo** se sigue validando aguas abajo (`UNSUPPORTED_TYPE`/`INVALID_VALUE`, conversión, adaptador); el conjunto resultante **nunca amplía** lo permitido por la capa de persistencia.

### Alias

* `@Filterable(externalName = …)` (vacío = nombre del campo) + `FilterableModel.aliases()` (external → internal); **se unen**; query-params aporta su propio `aliases` (se aplica **antes**, key→key') **encadenado** (query-params primero; luego `FilterableFields`); **evitar duplicar**; dos alias al mismo campo interno no duplican; conflicto alias↔campo interno ⇒ **falla cerrado**; reservados excluidos.
* Chequear **siempre nombre interno tras alias**; un alias **no abre** un campo no declarado; el campo emitido en `FilterCondition` es el **nombre interno**.

### Nested `a.b`

* `@Filterable` en `a` **no** implica `a.b`. Permitir `a.b` si (`nested=true` en `a` **y** `@Filterable` en `b` en el tipo anidado de `a`, o `b` filtrable allí) **o** **camino explícito** (`a.b` en `filterableFields()`, o `@Filterable` en `a` + ruta explícita).
* **Chequear raíz vs camino completo**; no abrir todo; `@Filterable` en `b` **no** abre `a.b` sin `nested=true` en `a` o camino explícito; raíz `a` filtrable **no** implica `a.b`.
* Operadores del **campo hoja** (`b`). Tipo anidado no resoluble ⇒ **falla cerrado**. Protección contra **ciclos**.
* `InMemoryFilter` ya lee `a.b`. JPA: `a.b` implica join aguas abajo; la allowlist es **ortogonal**; reservados `page/size/sort` no.

### `page` / `size` / `sort`

No son campos filtrables; **no se anotan**; **no se listan**; `page`/`size`/`sort` incluido vía alias no reabre; con `entityType` siguen excluidos; query-params ya los excluye (clave original, antes de alias). No son `@Filterable`.

### `IFilterParser` + `entityType`; `IFilterSyntax` **no** sirve para restringir

* `IFilterParser.parse(String field, String rawValue)` es el **único** método; `field` llega ya resuelto por alias; **no recibe el tipo de entidad**; `rawValue == null || rawValue.isEmpty()` → `Optional.empty()`. La restricción va **aquí**, no en `IFilterSyntax`.
* **`IFilterSyntax` no puede rechazar un campo**: `supports(String rawValue)` **no recibe el campo**; `EqualitySyntax` (último eslabón; `defaultSyntaxes() = [PipeSyntax, InSyntax, BetweenSyntax, EqualitySyntax]`) `supports` **siempre `true`**; `DefaultFilterParser` usa la primera sintaxis que acepta. **No usar `IFilterSyntax` para la allowlist**; no restringir en `IFilterSyntax`.
* Restringir con `FilterableFilterParser` (o envolver `IFilterParser` manualmente); `FilterableFilterParser` **no reemplaza `DefaultFilterParser` por defecto**.

### `InMemoryFilter`

`io.github.roony11_1.specification.core.memory.InMemoryFilter` es el ejecutor de referencia en memoria: lee campo por **nombre interno** (record-component, getter `getX`/`isX`, campo; herencia; `a.b` anidado); **ya rechaza campo inexistente** con `FilterException` `INVALID_FIELD`; condiciones no filtrables no llegan si se construyen con la allowlist. **La allowlist aplica en construcción** (`FilterableFilterParser` / `FilterableFields.validate`); `FilterableFields.validate` puede reusarse para defensa en profundidad. **Opcional (Paso 8):** los overloads aditivos `filter(items, conditions, FilterableFields)` (`FilterConditions` o `List<FilterCondition>`) **re-aplican** `FilterableFields.validate` sobre cada condición (**default-deny**; `INVALID_FIELD`/`INVALID_OPERATOR`) **además** del check de campo inexistente; `filterableFields == null` o las firmas sin él ⇒ **comportamiento actual intacto**; sin `FilterableFields` no re-aplica la allowlist. **No breaking**; **no es control de acceso BD**.

### Ejemplo (estrategia híbrida)

```java
import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.core.filter.Filterable;
import io.github.roony11_1.specification.core.filter.FilterableFields;
import io.github.roony11_1.specification.core.filter.FilterableFilterParser;
import io.github.roony11_1.specification.core.filter.FilterableModel;
import io.github.roony11_1.specification.core.memory.InMemoryFilter;

// Fuente primaria: @Filterable. Sin modelo, lo anotado basta; default-deny.
public record Producto(
        @Filterable String nombre,                                            // todos los operadores
        @Filterable(operators = FilterOperator.EQ) String estado,             // solo EQ
        @Filterable(externalName = "precioMin") Integer precio,               // alias público -> interno `precio`
        Integer secreto,                                                      // no anotado => no filtrable
        @Filterable(nested = true) Direccion direccion                        // a.b si `b` es filtrable en Direccion
) {}

public record Direccion(@Filterable String ciudad, String calle) {}

// Uso con la estrategia híbrida:
FilterableFilterParser parser = FilterableFilterParser.of(Producto.class);

FilterConditions conditions = new FilterConditions();
parser.parse("nombre", "like|Teclado").ifPresent(conditions::add);
parser.parse("estado", "eq|ACTIVO").ifPresent(conditions::add);
parser.parse("precioMin", "gte|100").ifPresent(conditions::add);   // alias -> `precio` interno
parser.parse("direccion.ciudad", "Monterrey").ifPresent(conditions::add);   // nested
// parser.parse("secreto", "x");                                   // FilterException INVALID_FIELD
// parser.parse("estado", "like|ACTIVO");                          // FilterException INVALID_OPERATOR

List<Producto> filtrados = new InMemoryFilter().filter(productos, conditions);

// FilterableModel opcional para ajustar/override (modelo presente => manda):
FilterableModel model = new FilterableModel() {
    @Override public java.util.Set<String> filterableFields() { return java.util.Set.of("nombre", "precio"); }
    @Override public java.util.Set<FilterOperator> allowedOperators(String field) {
        return "precio".equals(field) ? java.util.EnumSet.of(FilterOperator.GTE, FilterOperator.LTE)
                                      : java.util.EnumSet.allOf(FilterOperator.class);
    }
    @Override public java.util.Map<String, String> aliases() { return java.util.Map.of("precioMin", "precio"); }
};

FilterableFields fields = FilterableFields.of(Producto.class, model);   // explícito; gana sobre @Filterable
FilterableFilterParser restricted = new FilterableFilterParser(fields);
fields.validate(new FilterCondition("nombre", FilterOperator.EQ, "x")); // lanza si no filtrable / operador no permitido

// o simplemente:
FilterableModel simple = FilterableModel.of("nombre", "precio");       // allowlist simple
FilterableModel nothing = FilterableModel.none();                       // nada filtrable
```

También puede implementarse `FilterableModel` en la propia entidad; `FilterableFields.of(entity)` lo detecta. `FilterableFields.of(entity, null)` ⇒ **solo anotaciones**.

### Seguridad

* **Allowlist de entrada**, **default-deny**, **fail-closed**; **no es control de acceso BD**; la capa de persistencia **no debe confiar solo** en esto.
* Construir `Criteria`/`Specification`; **nunca concatenar SQL**; `a.b` en JPA implica join; **no loguear valores sensibles**; `page`/`size`/`sort` fuera.
* **No enumerar al cliente** la allowlist ni los campos permitidos en el mensaje; `FilterErrorCode` estable; sin nueva enumeración de error; sin acceso a campos no permitidos.
* Restringir **operadores sensibles** (`LIKE`, rangos…) por campo y aplicar política aguas abajo; el conjunto resultante nunca amplía lo permitido por la capa de persistencia.
* **Hibernate `@Filter`/`@FilterDef` distinto** (inyecta `WHERE`; no es seguridad; core no depende de Hibernate); **Spring `@Filterable` no existe**; no requerir Spring; no tocar JPA/Spring/R2DBC.
* **Aditivo, sin breaking**; sin nueva dependencia; sin cambios de comportamiento para firmas actuales.

## Construcción manual

Las condiciones también pueden construirse directamente sin utilizar una cadena de query parameters:

```java
import java.util.List;

import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterOperator;

FilterConditions conditions = FilterConditions.of(
        new FilterCondition("precio", FilterOperator.GTE, "100"),
        new FilterCondition("estado", FilterOperator.IN, "ACTIVO,INACTIVO")
);

// O con una List:
List<FilterCondition> filtros = List.of(
        new FilterCondition("nombre", FilterOperator.LIKE, "teclado"),
        new FilterCondition("precio", FilterOperator.BETWEEN, "100", "300"),
        new FilterCondition("estado", FilterOperator.IS_NOT_NULL, null)
);

FilterConditions fromList = new FilterConditions(filtros);
```

El constructor de `FilterCondition` valida la aridad según `FilterOperator` (uno o dos valores, o ninguno para los unarios).

Posteriormente estas condiciones pueden ser utilizadas por el adaptador correspondiente. Para combinar con **AND/OR/NOT**, usar `FilterConditions.toExpression()` o construir un `FilterExpression` (ver [Combinación lógica](#combinación-lógica-and-or-not)).

## Ejecución en memoria

`io.github.roony11_1.specification.core.memory.InMemoryFilter` es un ejecutor de referencia que aplica `FilterConditions` sobre una `List` sin ningún adaptador de persistencia. Útil para pruebas, prototipos y ejemplos; no sustituye a `roony-specification-jpa` en producción.

```java
import java.util.List;

import io.github.roony11_1.specification.core.filter.FilterCondition;
import io.github.roony11_1.specification.core.filter.FilterConditions;
import io.github.roony11_1.specification.core.filter.FilterOperator;
import io.github.roony11_1.specification.core.memory.InMemoryFilter;

public record Producto(String nombre, Integer precio, String estado) {}

List<Producto> productos = List.of(
        new Producto("Teclado", 120, "ACTIVO"),
        new Producto("Mouse", 80, "INACTIVO"),
        new Producto("Monitor", 300, "ACTIVO")
);

FilterConditions conditions = FilterConditions.of(
        new FilterCondition("precio", FilterOperator.GTE, "100"),
        new FilterCondition("estado", FilterOperator.EQ, "ACTIVO")
);

List<Producto> filtrados = new InMemoryFilter().filter(productos, conditions);
// [Producto[nombre=Teclado, precio=120, estado=ACTIVO],
//  Producto[nombre=Monitor, precio=300, estado=ACTIVO]]
```

Comportamiento:

* Las condiciones se combinan con `AND`; los 12 operadores están soportados. Para **OR / NOT / agrupación** usa `FilterExpression` (ver [Combinación lógica](#combinación-lógica-and-or-not)): `filter(items, expr)` y `filter(items, expr, filterableFields)`.
* Devuelve una lista inmutable nueva, conservando el orden original; los elementos `null` se ignoran.
* Lista de condiciones vacía → devuelve todos los elementos no nulos.
* Conversión de valores al tipo real del campo mediante `IValueConverter` (`new InMemoryFilter(converter)` permite inyectar uno propio).
* Lectura de campos por nombre: componentes de `record`, getters (`getX()` / `isX()`) o campo declarado; rutas anidadas con puntos (`direccion.ciudad`).
* Campo `null`: la condición es `UNKNOWN` (salvo `IS_NULL` / `IS_NOT_NULL`) y la fila se descarta, como en un `WHERE` de SQL (semántica 3VL compartida con JPA/R2DBC).
* Campo inexistente, valor no convertible o tipo no comparable → `FilterException`.
* **Defensa en profundidad (opcional, Paso 8):** `filter(items, conditions, FilterableFields)` re-aplica `FilterableFields.validate` sobre cada condición (`INVALID_FIELD`/`INVALID_OPERATOR`, default-deny) además del check de campo inexistente; sin `FilterableFields` comportamiento actual. Ver [Campos filtrables (allowlist)](#campos-filtrables-allowlist).

## Arquitectura

`roony-specification-core` es la capa central de la familia `roony-specification`.

```text
                    roony-specification-core
                              │
                    FilterConditions
                              │
              ┌───────────────┴───────────────┐
              ▼                               ▼
   roony-specification-jpa          Otros adaptadores
              │
              ▼
       Jakarta Criteria API
              │
              ▼
       JPA / Hibernate
```

En una aplicación Spring Data JPA:

```text
HTTP Query Parameters
        │
        ▼
query-params
        │
        ▼
specification-core
        │
        ▼
specification-jpa
        │
        ▼
specification-spring
        │
        ▼
Spring Data JPA
```

Cada módulo mantiene una responsabilidad específica:

* `roony-specification-core` — modelo y semántica de los filtros.
* `roony-specification-query-params` — interpretación de parámetros de consulta.
* `roony-specification-jpa` — adaptación a Jakarta Criteria API.
* `roony-specification-r2dbc` — adaptación a Spring Data R2DBC (`Criteria`).
* `roony-specification-spring` — integración con Spring Data JPA.

## Errores

Los errores relacionados con filtros se representan mediante `FilterException`.

Se utiliza ante situaciones como:

* Sintaxis inválida.
* Operadores inexistentes.
* Valores con tipos incompatibles.
* Cantidad incorrecta de valores.
* Rutas de propiedades inválidas.

La excepción pertenece al core y no depende de una tecnología web concreta.

Las integraciones superiores pueden adaptar estos errores al mecanismo de manejo de errores de su framework.

## Dependencias

El objetivo del core es mantener una superficie de dependencias mínima y no acoplar el modelo de filtros a un framework específico.

Las implementaciones de persistencia y las integraciones con frameworks se encuentran en módulos separados.

## Proyecto relacionado

* `roony-specification-query-params` — Conversión de query parameters a condiciones de filtrado.
* `roony-specification-jpa` — Adaptación de las condiciones a Jakarta Criteria API.
* `roony-specification-spring` — Integración con Spring Data JPA.
* `roony-error` — Manejo y representación de errores en integraciones compatibles.

## Versionado

El proyecto utiliza versionado semántico mediante versiones publicadas en Maven Central.

La versión actual es:

```text
2.4.0
```

### Novedades 2.4.0

* `FilterPolicy` (`STRICT` por defecto / `OPEN`), `@FilterMode` en el modelo y `@NotFilterable` (gana siempre, incluso sobre `@Filterable`).
* `AbstractFilterBuilder`: la clase de entidad se pasa directa al constructor; `policy(FilterPolicy)` como override puntual; default `STRICT` declarado en el builder.
* `withFilterable(Class<?>)` y `withFilterable(Class<?>, FilterableModel)` quedan deprecados (`@Deprecated(forRemoval = true)`) y siguen funcionando igual durante la minor.
* `FilterableFields.of(Class, FilterableModel, FilterPolicy)`, `withPolicy(FilterPolicy)` y `policy()`.
* Tests de `STRICT`/`OPEN`, `@NotFilterable` en campos/getters/records, `@FilterMode` y precedencia de overrides.

## Migración desde 1.x

2.0.0 es una major. Cambios incompatibles:

| 1.x | 2.0.0 |
| --- | --- |
| `core.FilterCondition` | `core.filter.FilterCondition` |
| `core.FilterConditions` | `core.filter.FilterConditions` |
| `core.FilterOperator` | `core.filter.FilterOperator` |
| `core.FilterException` | `core.exceptions.FilterException` |
| `core.FilterParser.parseAndAdd(...)` | `core.parser.IFilterParser.parse(...)`, devuelve `Optional<FilterCondition>`; `DefaultFilterParser.withDefaults()` |
| `core.ValueConverter` (static `convertValue` / `convertList`) | `core.converter.IValueConverter` + `core.converter.DefaultValueConverter` (instancia, `convert` / `convertList`) |
| `.withAliases(...)` | los aliases se resuelven en `roony-specification-query-params` (`QueryParamsFilterParser.parse(params, aliases)`) |
| `FilterException` sin clasificación | `FilterException.getCode()` (`FilterErrorCode`), `getField()`, `getDetail()` |

2.0.0 requiere Java 21.

Los operadores de filtro (`eq`, `neq`, `like`, `ilike`, `gt`, `gte`, `lt`, `lte`, `in`, `between`, `is_null`, `is_not_null`, en mayúsculas o minúsculas) no cambian. 2.0.0 añade el escape `\|` (y `\\`) para valores que contienen `|`.

## Licencia

Este proyecto está disponible bajo la licencia MIT.