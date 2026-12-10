# Personalización de la salida en flow-weaver

Este documento explica cómo **personalizar la emisión del log** de flow-weaver implementando tu propio `FlowWeaverResultHandler`. Útil cuando quieres enviar el resultado a un bus de eventos, una base de datos, un endpoint, o un formato propio, en lugar del log por consola por defecto.

Más ejemplos (incluido el contrato de configuración por nodos y la carga de un archivo de configuración extra) en [`EJEMPLOS.md`](./EJEMPLOS.md).

---

## Índice

- [1. Punto de extensión: `FlowWeaverResultHandler`](#1-punto-de-extensión-flowweaverresulthandler)
- [2. El handler por defecto](#2-el-handler-por-defecto)
- [3. Datos disponibles en `FlowWeaverResponse`](#3-datos-disponibles-en-flowweaverresponse)
  - [3.1 `requestDTO`](#31-requestdto)
  - [3.2 `fields`](#32-fields)
    - [Origen y forma de las claves](#origen-y-forma-de-las-claves)
- [4. Cómo registrar tu propio handler](#4-cómo-registrar-tu-propio-handler)
- [5. Contrato de estatus para implementadores](#5-contrato-de-estatus-para-implementadores)
- [6. Ejemplo completo](#6-ejemplo-completo)
- [7. Buenas prácticas](#7-buenas-prácticas)

---

## 1. Punto de extensión: `FlowWeaverResultHandler`

La interfaz pública de personalización es:

```java
public interface FlowWeaverResultHandler {
    void handle(FlowWeaverResponse rs) throws FlowWeaverException;
}
```

`FlowWeaverAspectService` construye el `FlowWeaverResponse` (con el `RequestDTO`, el frame aplanado, las duraciones, la firma/respuesta del método y el DTO de la anotación) e invoca `handle(rs)` al final de cada `@BusinessLog` / `@AuditTrail`. Lo que hagas dentro de `handle` es tu decisión: imprimir, persistir, publicar, etc.

El número máximo de intentos de esta invocación se controla con `flow-weaver.behavior.max-attempts` (ver la sección 2.2 de [`CONFIGURACION.md`](./CONFIGURACION.md)). Un reintento solo ocurre ante `FlowWeaverException` recuperable y vuelve a invocar el mismo handler; la librería no repara fallos externos, por lo que la implementación custom debe corregir la causa para que el siguiente intento sea útil. Si el handler falla sin recuperación o se agotan los intentos, la traza por default se emite solo cuando `flow-weaver.behavior.print-fallback` está en `true` (default; ver la sección 2.3).

---

## 2. El handler por defecto

Si no defines uno propio, la librería usa `LoggingFlowWeaverResultHandler` (registrado con `@ConditionalOnMissingBean(FlowWeaverResultHandler.class)` en `FlowWeaverConfig`). Imprime en consola:

```
##################################################
 - Flow Weaver Result(id|group|code)
<frame formateado según FlowWeaverFrameProperties>
 - Flow Weaver Errors(id|group|code)   (solo si show-errors y hay resoluciones con error)
##################################################
```

Los marcadores ` - Flow Weaver Result(...)` y ` - Flow Weaver Errors(...)` son fijos, al igual que el `|` entre `id|group|code` y las etiquetas `key=...`, `message=...` y `suggestion=...` de la sección de errores. Si solo quieres cambiar el formato del frame, usa `flow-weaver.frame.*`; para cambiar el destino o el formato de raíz, define tu propio handler.

---

## 3. Datos disponibles en `FlowWeaverResponse`

| Getter | Tipo | Descripción |
|---|---|---|
| `getMethodSignature()` | `String` | Firma del método anotado en JSON. |
| `getMethodResponse()` | `String` | Respuesta del método anotado en JSON. |
| `getMappedDuration()` | `String` | Duración del mapeo de datos en flow-weaver. |
| `getMethodSnapshotDTO()` | `MethodSnapshotDTO<?>` | Snapshot de la firma; incluye `methodDuration`, `exceptionDetail`, `originThreadName` e `interceptedThreadName`. |
| `getAnnotationDTO()` | `BusinessLogDTO` | DTO resuelto desde la anotación (`BusinessLogDTO` o `AuditTrailDTO`; en este último expone `businessLogCode`). |
| `getRequestDTO()` | `RequestDTO` | Resultado final de la resolución. Ver la sección 3.1. |
| `getFields()` | `Map<String, Object>` | Frame aplanado. Ver la sección 3.2. |

### 3.1 `requestDTO`

`RequestDTO` extiende `SimpleRequestDTO` y expone un mapa `resolutions`:

| Campo | Tipo | Descripción |
|---|---|---|
| `id` (`fw_request_id`) | `String` | Identificador único del log. |
| `group` | `String` | Grupo del flujo. |
| `code` | `String` | Código del flujo. |
| `description` | `String` | Descripción resuelta. |
| `status` | `String` | Estado/resultado de la operación. |
| `result` | `String` | Resultado principal. |
| `mode` | `String` | Modo aplicado (`STATIC`/`DYNAMIC`/`MERGED`). |
| `phase` | `Phase` | Fase del flujo. |
| `data` | `DataDTO` | Datos de entrada/salida (`in`, `out`, `in-out`). |
| `resolutions` | `Map<String, ResolutionResult>` | Resoluciones de cada campo, con su estado y error (ver abajo). |

**`ResolutionResult`** (en `mx.bastekor.flowweaver.resolver`) contiene: snapshot, alcance, expresión, sugerencia de ruta, valor resuelto, si falló (boolean), duración y ruta resuelta; y un `ResolutionError` (mensaje + sugerencias) en caso de fallo.

> `requestDTO` se serializa (vía su `toString()` / JSON) con `@JsonInclude(NON_NULL)`, por lo que los campos nulos no aparecen en la salida por defecto.

> Si la anotación o su configuración no se pudieron resolver, el frame lleva `process_status=INTERNAL_ERROR` y el DTO de fallback trae `id=ID_ERR#`, `group=GC_ERR#`, `code=C_ERR#` y `resolutions` vacío. Es una señal de configuración incorrecta del implementador, no un flujo degradado normal.

### 3.2 `fields`

`Map<String, Object>` con el frame ya aplanado por `FrameExtractor`. Respeta `flow-weaver.behavior.max-depth` y las propiedades de `flow-weaver.frame` (`excluded-keys`, `exclude-data-in-keys`, `exclude-data-out-keys`, `exclude-data-in-out-keys`, `skip-nulls`, `skip-blanks`, `skip-nulls-and-blanks`, separadores y modo). El mapa `resolutions` no se aplana.

| Clave | Tipo | Descripción |
|---|---|---|
| (claves del frame) | `Object` | Campos del `RequestDTO` aplanados y sus valores (según `FlowWeaverFrameProperties`). |
| `method_duration` | `String` | Duración del método interceptado. |
| `mapped_duration` | `String` | Duración del mapeo de datos. |
| `origin_thread_name` | `String` | Hilo donde se originó la ejecución. |
| `intercepted_thread_name` | `String` | Hilo donde el aspecto interceptó el método. |
| `process_status` | `StatusEnum` | Estatus de procesamiento de flow-weaver (por defecto `INTERNAL_SUCCESS`; en reintentos conserva el estatus de la falla). |

> `FlowWeaverAspectService` deja esos cuatro valores ya resueltos en `rs.getFields()` antes de invocar cualquier handler (por defecto o custom). `mapped_duration` se recalcula en cada intento. El handler solo formatea o persiste; no necesita enriquecer el mapa manualmente.

#### Origen y forma de las claves

**No existe una normalización automática a snake_case.** La key final de `fields` depende del origen del valor y se forma por concatenación literal. Esto es importante porque `flow-weaver.frame.excluded-keys` compara contra la key final **exacta**, no contra el nombre Java ni contra el nombre configurado en `@DataParam`.

| Origen | Regla de formación | Ejemplo de key final |
|---|---|---|
| Campos del `RequestDTO` y su herencia | Se usa el valor de `@JsonProperty`; por contrato actual es snake_case. | `fw_request_id`, `app_name`, `data_in_out` |
| `@DataParam` en `dataIn` | Prefijo fijo `data_in_` + `key` literal. | `data_in_userId` |
| `@DataParam` en `dataOut` | Prefijo fijo `data_out_` + `key` literal. | `data_out_userId` |
| `@DataParam` en `dataInOut` | Prefijo fijo `data_in_out_` + `key` literal. | `data_in_out_userId` |
| POJO procesado con `FrameExtractor` sin `@JsonProperty` | Se usa `field.getName()` literal. | `customerId`, `address_streetName` |
| POJO procesado con `FrameExtractor` y `@JsonProperty` | Se usa el valor literal de la anotación, sin importar el estilo. | `customer_id` o `customerId` |
| Entrada de un `Map` | Prefijo acumulado + `_` + key literal del mapa. | `data_out_userId` |
| Objeto anidado | Prefijo acumulado + `_` + key literal del campo. | `address_streetName` |

Reglas concretas del aplanado:

1. **`@DataParam.key` se usa tal cual.** `key = "userId"` produce `data_out_userId`; no produce `data_out_user_id`.
2. **El prefijo depende de la lista.** Un mismo `key` en `dataIn`, `dataOut` y `dataInOut` genera tres keys distintas: `data_in_<key>`, `data_out_<key>` y `data_in_out_<key>`.
3. **Los `Map` no se aplanan recursivamente.** `FrameExtractor.expandMap` inserta `prefix + "_" + key` con el valor tal cual; si el valor es otro `Map` o un POJO, se conserva como objeto, no se descompone.
4. **Los objetos anidados sí se recorren.** Se agrega un `_` por cada nivel, pero cada segmento conserva su nombre o su `@JsonProperty` literal.
5. **Un mapa vacío no genera keys hijas.** Un mapa `null` genera la key padre con valor `null`. En el flujo normal de la librería, cuando no hay `dataInOut` se inserta `data_in_out=null`; cuando sí hay entradas, se insertan `data_in_out_<key>` y no se agrega la key padre `data_in_out`.
6. **`max-depth` solo aplica al recorrido de objetos anidados**, no a la expansión de `Map`. Un mapa se expande completo en el nivel donde se encuentra.
7. **Se omiten** campos `static`, `transient`, sintéticos y los marcados con `@JsonIgnore`.

Ejemplo con una anotación:

```java
@BusinessLog(
        dataOut = {
                @DataParam(key = "userId", value = "response.user.id")
        }
)
```

En `fields` aparece:

```text
data_out_userId=...
```

Entonces el filtro correcto es:

```properties
flow-weaver.frame.excluded-keys[0]=data_out_userId
```

No funcionan `userId`, `user_id` ni `data-out-userId`: la comparación es sensible a mayúsculas y al prefijo.

Si no quieres escribir el prefijo a mano, usa la lista del grupo correspondiente. La entrada es el sufijo literal y la librería antepone el prefijo:

| Propiedad | Prefijo interno | Entrada | Key final |
|---|---|---|---|
| `exclude-data-in-keys` | `data_in_` | `userId` | `data_in_userId` |
| `exclude-data-out-keys` | `data_out_` | `userId` | `data_out_userId` |
| `exclude-data-in-out-keys` | `data_in_out_` | `userId` | `data_in_out_userId` |

```yaml
flow-weaver:
  frame:
    exclude-data-in-keys:
      - userId
    exclude-data-out-keys:
      - userId
    exclude-data-in-out-keys:
      - userId
```

No incluyas el prefijo en la entrada: `data_out_userId` dentro de `exclude-data-out-keys` buscaría `data_out_data_out_userId`. Tampoco normalices a snake_case si la anotación declaró camelCase.

Estas listas no excluyen las claves padre `data_in`, `data_out` ni `data_in_out`; para eso usa `excluded-keys` con la key exacta.

#### Fusión con los valores naturales

`FlowWeaverAspectService` construye `fields` en este orden:

```java
fields.put(PROCESS_STATUS, INTERNAL_SUCCESS);
// method_duration, origin_thread_name, intercepted_thread_name
fields.putAll(frameExtractor.extract(rs.getRequestDTO(), maxDepth));
```

La fusión es **superficial**: si una key del aplanado coincide con una key natural, el valor del aplanado **sobrescribe** al natural. En un `LinkedHashMap`, sobrescribir no cambia la posición de la key, solo su valor.

Esto también aplica si un handler custom mezcla datos propios:

```java
rs.getFields().putAll(miMapa); // las keys de miMapa ganan
```

No hay fusión profunda ni detección de colisiones. Si el POJO externo declara `processStatus` sin `@JsonProperty`, no colisiona con `process_status`; convivirán dos keys distintas con el mismo significado. Si declara `@JsonProperty("process_status")`, sí sobrescribe el valor natural.

#### Exclusión de claves y la sección de errores

`excluded-keys` y las listas `exclude-data-in-keys`, `exclude-data-out-keys` y `exclude-data-in-out-keys` filtran únicamente las entradas del frame. **No filtran `requestDTO.getResolutions()`**, por lo que una key excluida puede seguir apareciendo en la sección `Flow Weaver Errors(...)` o en las resoluciones de `ERROR_DIAG`/`JSON_LINE`.

Además, una key configurada que no exista en el frame genera un `WARN` por key y por evento. Esto suele pasar cuando se configura el nombre Java (`userId`) en lugar de la key final (`data_out_userId`), cuando se usa snake_case para un `@DataParam` que se declaró en camelCase, o cuando se incluye el prefijo en una de las listas por grupo. En estas últimas, el aviso muestra la entrada original y la key final resuelta.

Las tres listas por grupo y `excluded-keys` se combinan: la unión de todas las claves configuradas es la que se excluye. Los `skip-nulls`, `skip-blanks` y `skip-nulls-and-blanks` se aplican después de la exclusión y solo sobre las entradas que quedaron.

---

## 4. Cómo registrar tu propio handler

La librería usa `@ConditionalOnMissingBean(FlowWeaverResultHandler.class)`: si tu aplicación define un bean de tipo `FlowWeaverResultHandler`, Spring **usará el tuyo** en lugar de `LoggingFlowWeaverResultHandler`.

En tu proyecto de consumo, crea una clase `@Component` que implemente la interfaz:

```java
@Component
public class MyResultHandler implements FlowWeaverResultHandler {
    @Override
    public void handle(FlowWeaverResponse rs) throws FlowWeaverException {
        // rs.getRequestDTO(), rs.getFields(), rs.getMappedDuration(), ...
    }
}
```

> Por el `@ComponentScan(basePackages = "mx.bastekor.flowweaver")` de la librería, basta con que tu bean sea un `@Component`/`@Service`/`@Bean` en cualquier paquete escaneado por **tu** aplicación.

---

## 5. Contrato de estatus para implementadores

`StatusEnum` agrupa los estatus por **origen**. Antes de implementar tu handler, entiende quién usa cada grupo:

| Grupo | Quién lo usa | Uso |
|---|---|---|
| `SOURCE_*` (`SOURCE_SUCCESS` / `SOURCE_FAILURE`) | El **aspecto** (`FlowWeaverAspect`) | Resultado del método de negocio interceptado. No es responsabilidad del handler. |
| `INTERNAL_*` (`INTERNAL_SUCCESS` / `INTERNAL_ERROR`) | La **librería** | Procesamiento interno: éxito y errores/invariantes de configuración (por ejemplo, separadores idénticos en `SINGLE_LINE`). No es responsabilidad del handler. |
| `EXTERNAL_*` (`EXTERNAL_SUCCESS` / `EXTERNAL_FAILURE` / `EXTERNAL_ERROR`) | **Tú, el implementador del handler** | Frontera de entrega/persistencia hacia afuera de la librería. **Obligatorios para tu handler.** |

> **Regla:** quien implemente `FlowWeaverResultHandler` **debe** utilizar `EXTERNAL_*`. Los `INTERNAL_*` son responsabilidad interna de la librería y no deben emitirse desde el handler de un consumidor; si tu handler no logra entregar/persistir el resultado, lanza `FlowWeaverException(..., EXTERNAL_FAILURE)`.

`EXTERNAL_SUCCESS` aplica cuando quieres reportar una entrega correcta de forma explícita; `EXTERNAL_FAILURE` o `EXTERNAL_ERROR`, cuando la entrega/persistencia falla. El framework captura todos y los registra sin romper el flujo del negocio.

Para reintentos controlados usa el constructor con tercer argumento: `new FlowWeaverException(message, StatusEnum.EXTERNAL_FAILURE, true)` marca el fallo como **recuperable** y permite otro intento. Sin ese argumento (o con `false`) el fallo se considera sin recuperación: se registra el error y, si `print-fallback` está activo, se emite la traza por default. Al agotar los intentos también se emite esa traza.

Un reintento vuelve a invocar el mismo handler; la librería no repara la causa externa. Si el handler puede corregirla (por ejemplo, reabrir conexión, ajustar formato/destino), debe hacerlo durante el intento fallido antes de lanzar la excepción recuperable. Si no puede corregirla, usa `max-attempts: 1` o lanza una excepción no recuperable.

Los dos controles relacionados con tu handler se pueden declarar en cualquiera de estos formatos:

```yaml
flow-weaver:
  behavior:
    max-attempts: 3        # intentos totales; máximo 10
    print-fallback: true   # traza por default ante fallo sin recuperación o agotamiento
```

```properties
flow-weaver.behavior.max-attempts=3
flow-weaver.behavior.print-fallback=true
```

---

## 6. Ejemplo completo

Enviar el resultado a un logger estructurado y, además, a un repositorio (seudocódigo de integración):

```java
package com.miapp.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class JsonResultHandler implements FlowWeaverResultHandler {

    private final ObjectMapper objectMapper;
    // private final AuditRepository auditRepository;

    @Override
    public void handle(FlowWeaverResponse rs) throws FlowWeaverException {
        try {
            // 1. Emite el frame en una sola línea JSON.
            log.info(objectMapper.writeValueAsString(rs.getFields()));

            // 2. Publica el requestDTO completo a tu sistema de auditoría.
            // auditRepository.save(rs.getRequestDTO());
        } catch (Exception e) {
            // Al lanzar FlowWeaverException, el framework registra el error.
            throw new FlowWeaverException("No se pudo procesar el resultado", StatusEnum.EXTERNAL_FAILURE, e);
        }
    }
}
```

> Nota: `StatusEnum` se importa desde `mx.bastekor.flowweaver.enums`. Lanzar `FlowWeaverException` permite al framework clasificar el error (`EXTERNAL_FAILURE`) sin romper el flujo del consumidor.

---

## 7. Buenas prácticas

- **No bloquees el hilo del negocio**: `handle` se invoca en el executor asíncrono, pero aún así mantenlo rápido; el fallo aquí no revierte la transacción del método.
- **Usa siempre `EXTERNAL_*` en tu handler** (ver la sección 5): lanza `FlowWeaverException(..., EXTERNAL_FAILURE)` cuando no puedas entregar/persistir el resultado.
- **No emitas `INTERNAL_*` desde tu handler**: son de la librería; si los usas, interfieres con su mecanismo de intentos.
- **Conserva `requestDTO` para el detalle completo** y `fields` para el formato plano/ligero.
- **Ten en cuenta `flow-weaver.behavior.max-attempts`**: un `EXTERNAL_FAILURE` recuperable se reintenta hasta ese número de intentos totales; al agotarse se registra un error y el flujo de negocio continúa. La traza default posterior depende de `flow-weaver.behavior.print-fallback`.
- Si solo quieres cambiar **el formato** (no el destino), usa `flow-weaver.frame.*` en la configuración en lugar de escribir un handler (ver [`CONFIGURACION.md`](./CONFIGURACION.md)).
