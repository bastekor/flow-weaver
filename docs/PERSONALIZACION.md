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

El número máximo de intentos de esta invocación se controla con `flow-weaver.behavior.max-attempts` (ver la sección 2.2 de [`CONFIGURACION.md`](./CONFIGURACION.md)). Si el handler falla sin recuperación o se agotan los intentos, la traza por default se emite solo cuando `flow-weaver.behavior.print-fallback` está en `true` (default; ver la sección 2.3).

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
| `getMethodSnapshotDTO()` | `MethodSnapshotDTO<?>` | Snapshot de la firma; incluye `methodDuration`. |
| `getAnnotationDTO()` | `BusinessLogDTO` | DTO resuelto desde la anotación (`BusinessLogDTO` o `AuditTrailDTO`). |
| `getRequestDTO()` | `RequestDTO` | Resultado final de la resolución. Ver la sección 3.1. |
| `getFields()` | `Map<String, Object>` | Frame aplanado. Ver la sección 3.2. |

### 3.1 `requestDTO`

`RequestDTO` extiende `SimpleRequestDTO` y expone un mapa `resolutions`:

| Campo | Tipo | Descripción |
|---|---|---|
| `id` (`request_id`) | `String` | Identificador único del log. |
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

> Si la anotación o su configuración no se pudieron resolver, el frame lleva `processStatus=INTERNAL_ERROR` y el DTO de fallback trae `id=ID_ERR#`, `group=GC_ERR#`, `code=C_ERR#` y `resolutions` vacío. Es una señal de configuración incorrecta del implementador, no un flujo degradado normal.

### 3.2 `fields`

`Map<String, Object>` con el frame ya aplanado por `FrameExtractor`. Respeta `flow-weaver.behavior.max-depth` y las propiedades de `flow-weaver.frame` (`excluded-keys`, `skip-nulls`, `skip-blanks`, separadores y modo). El mapa `resolutions` no se aplana.

| Clave | Tipo | Descripción |
|---|---|---|
| (claves del frame) | `Object` | Campos del `RequestDTO` aplanados y sus valores (según `FlowWeaverFrameProperties`). |
| `methodDuration` | `String` | Duración del método interceptado. |
| `mappedDuration` | `String` | Duración del mapeo de datos. |
| `processStatus` | `StatusEnum` | Estatus de procesamiento de flow-weaver (por defecto `INTERNAL_SUCCESS`; en reintentos conserva el estatus de la falla). |

> `methodDuration` y `mappedDuration` los agrega `LoggingFlowWeaverResultHandler` antes de formatear. Si tu handler los necesita, agrégalos tú:

```java
rs.getFields().put("methodDuration",
        rs.getMethodSnapshotDTO() == null ? null : rs.getMethodSnapshotDTO().getMethodDuration());
rs.getFields().put("mappedDuration", rs.getMappedDuration());
```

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
