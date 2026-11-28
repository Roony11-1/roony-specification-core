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
* Ejecutor de referencia en memoria (`InMemoryFilter`) para pruebas y prototipos.
* Sin dependencia de Spring.
* Diseñado para ser utilizado por diferentes adaptadores de persistencia.

## Instalación

### Maven

```xml
<dependency>
    <groupId>io.github.roony11-1</groupId>
    <artifactId>roony-specification-core</artifactId>
    <version>2.0.0</version>
</dependency>
```

Requiere Java 21. El core no tiene dependencias de runtime.

> 2.0.0 todavía no está publicada en Maven Central (límite mensual de publicación).
> Mientras tanto puede instalarse localmente desde el repositorio:
>
> ```powershell
> git clone https://github.com/Roony11-1/roony-specification-core.git
> cd roony-specification-core
> mvn clean install -Dgpg.skip=true
> ```
>
> A partir de ahí la dependencia anterior se resuelve desde el repositorio local de Maven.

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

El core no resuelve aliases: recibe el nombre de campo ya resuelto por la capa de entrada.

La traducción de aliases pertenece a `roony-specification-query-params` (`QueryParamsFilterParser.parse(params, aliases)`).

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

Posteriormente estas condiciones pueden ser utilizadas por el adaptador correspondiente.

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

* Las condiciones se combinan con `AND`; los 12 operadores están soportados.
* Devuelve una lista inmutable nueva, conservando el orden original; los elementos `null` se ignoran.
* Lista de condiciones vacía → devuelve todos los elementos no nulos.
* Conversión de valores al tipo real del campo mediante `IValueConverter` (`new InMemoryFilter(converter)` permite inyectar uno propio).
* Lectura de campos por nombre: componentes de `record`, getters (`getX()` / `isX()`) o campo declarado; rutas anidadas con puntos (`direccion.ciudad`).
* Campo `null`: solo `IS_NULL` coincide.
* Campo inexistente, valor no convertible o tipo no comparable → `FilterException`.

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
2.0.0
```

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