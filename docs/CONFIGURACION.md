# Configuración de flow-weaver

Este documento describe todas las propiedades configurables de **flow-weaver**. La librería se configura mediante propiedades de Spring Boot (`application.yml` o `application.properties`). El prefijo raíz es `flow-weaver`.

Un ejemplo listo para copiar se encuentra en [`docs/application.example.yml`](./application.example.yml). La estructura completa, con todos los nodos y los `data-*` desglosados, está en [`flow-weaver-complete.example.yml`](./flow-weaver-complete.example.yml) y [`flow-weaver-complete.example.properties`](./flow-weaver-complete.example.properties). Cada archivo trae en la parte superior cómo renombrarlo e importarlo en una aplicación ya montada.

---

## Índice

- [1. Prefijos de configuración](#1-prefijos-de-configuración)
- [2. Comportamiento (`flow-weaver.behavior`)](#2-comportamiento-flow-weaverbehavior)
  - [2.1 `max-depth`](#21-max-depth)
  - [2.2 `max-attempts`](#22-max-attempts)
  - [2.3 `print-fallback`](#23-print-fallback)
- [3. Business Logs dinámicos (`flow-weaver.business-logs`)](#3-business-logs-dinámicos-flow-weaverbusiness-logs)
  - [3.1 Campos de cada BusinessLog](#31-campos-de-cada-businesslog)
  - [3.2 Modos: STATIC, DYNAMIC y MERGED](#32-modos-static-dynamic-y-merged)
- [4. Audit Trails dinámicos (`flow-weaver.audit-trails`)](#4-audit-trails-dinámicos-flow-weaveraudit-trails)
- [5. Marco de salida (`flow-weaver.frame`)](#5-marco-de-salida-flow-weaverframe)
  - [5.1 Propiedades del frame](#51-propiedades-del-frame)
  - [5.2 Salida DUAL_LINE](#52-salida-dual_line)
  - [5.3 Salida SINGLE_LINE](#53-salida-single_line)
  - [5.4 Ejemplos de exclusión y errores](#54-ejemplos-de-exclusión-y-errores)
- [6. Equivalencia con `application.properties`](#6-equivalencia-con-applicationproperties)

---

## 1. Prefijos de configuración

| Prefijo | Clase de configuración | Nivel | Descripción |
|---|---|---|---|
| `flow-weaver` | `FlowWeaverRootProperties` | Negocio | Mapas de `business-logs` y `audit-trails`. |
| `flow-weaver.frame` | `FlowWeaverFrameProperties` | Logs | Formato de salida del log de resultado. |
| `flow-weaver.behavior` | `FlowWeaverBehaviorProperties` | Comportamiento | Profundidad de anidamiento, intentos de entrega y traza por default ante fallos sin recuperación. |

Hay tres niveles claros: **negocio**, **logs** y **comportamiento**. El contrato explicado solo por nodos está en [`EJEMPLOS.md`](./EJEMPLOS.md).

---

## 2. Comportamiento (`flow-weaver.behavior`)

### 2.1 `max-depth`

Profundidad máxima de anidamiento al serializar la firma de entrada y salida del método anotado (`@BusinessLog` / `@AuditTrail`). Permite acotar el tamaño del JSON generado en objetos anidados.

| Tipo | Default |
|---|---|
| `int` | `3` |

```yaml
flow-weaver:
  behavior:
    max-depth: 5
```

```properties
flow-weaver.behavior.max-depth=5
```

### 2.2 `max-attempts`

Número máximo de **intentos totales** de invocación del `FlowWeaverResultHandler` por cada evento. Con el valor por defecto (`3`) hay 3 invocaciones como máximo (la inicial y, si falla, hasta 2 reintentos).

| Tipo | Default | Máximo permitido |
|---|---|---|
| `int` | `3` | `10` |

Reglas:

- `1..10`: se usa el valor indicado.
- `0` o negativo: se aplica **1 intento** y se emite un `WARN` al arranque.
- Mayor que `10`: se aplica **10** y se emite un `WARN` al arranque.

La validación ocurre al iniciar la aplicación (`FlowWeaverBehaviorProperties`), sin lanzar excepciones ni romper el flujo de negocio. Los mensajes están centralizados y muestran primero el valor recibido y después el valor efectivo aplicado:

```
WARN flow-weaver.behavior.max-attempts=20 excede el máximo permitido (10). Valor asignado por default de reintentos = '10'
WARN flow-weaver.behavior.max-attempts=0 no es un valor válido (debe ser >= 1). Valor asignado por default de reintentos = '1'
```

```yaml
flow-weaver:
  behavior:
    max-attempts: 3
```

```properties
flow-weaver.behavior.max-attempts=3
```

### 2.3 `print-fallback`

Controla si se emite la **traza por default** cuando el `FlowWeaverResultHandler` falla sin recuperación o cuando se agotan los intentos.

| Tipo | Default |
|---|---|
| `boolean` | `true` |

Se aplica en estas cinco situaciones:

- `INTERNAL_ERROR` no recuperable.
- `EXTERNAL_FAILURE` o `EXTERNAL_ERROR` no recuperable.
- Estatus de excepción no procesable por el servicio.
- `Exception` genérica lanzada por el handler.
- Agotamiento de `max-attempts` tras fallos recuperables.

Las excepciones **recuperables** continúan al siguiente intento y no emiten el fallback. Con `print-fallback: false` se siguen registrando los `WARN`/`ERROR` del fallo, pero no la traza default.

El fallback es intencionalmente fijo: crea un `FlowWeaverFrameProperties` nuevo con `show-errors=true`, `DUAL_LINE`, `entry-separator="|"` y `pair-separator="="`. **No lee `flow-weaver.frame.*`**, por eso esta propiedad vive en `behavior` y no en `frame`.

```yaml
flow-weaver:
  behavior:
    print-fallback: true
```

```properties
flow-weaver.behavior.print-fallback=true
```

---

## 3. Business Logs dinámicos (`flow-weaver.business-logs`)

Mapa de configuración de los `@BusinessLog`. **La clave es el `code` del `@BusinessLog`.**

Se emplea cuando la anotación tiene `mode = DYNAMIC` o `mode = MERGED` (ver [sección 3.2](#32-modos-static-dynamic-y-merged)). En `STATIC` este mapa se ignora porque los valores provienen directamente de la anotación.

> **Nota importante:** Si el `@BusinessLog` no define un `code` explícito, la librería genera uno con prefijo `BL#...` (aleatorio), lo cual hace impráctico usar la configuración dinámica. Para DYNAMIC/MERGED define siempre un `code` fijo.

```yaml
flow-weaver:
  business-logs:
    EXECUTE-PAYMENT:
      group: PAYMENTS
      code: EXECUTE-PAYMENT
      description: arg[1]
      mode: MERGED
      # ... resto de campos
```

### 3.1 Campos de cada BusinessLog

Cada entrada del mapa corresponde a un `BusinessLogDTO` con los siguientes campos:

| Campo | Tipo | Descripción |
|---|---|---|
| `correlationId` | `String` | Identificador de correlación (se ignora al hacer merge en `UtilMapper`). |
| `group` | `String` | Grupo/Categoría del flujo de negocio. |
| `code` | `String` | Código del flujo de negocio. Coincide con la clave del mapa. |
| `description` | `String` | Expresión a resolver para obtener la descripción. Soporta rutas JSON (p. ej. `arg[1]`, `request.clientId`). |
| `defaultDescription` | `String` | Descripción por defecto si la expresión no resuelve. |
| `value` | `String` | Expresión a resolver para el resultado principal (p. ej. `response.message`). |
| `defaultValue` | `String` | Valor por defecto del resultado si no resuelve. |
| `exception` | `String` | Expresión a resolver para el mensaje de excepción (p. ej. `exception.message`). |
| `defaultException` | `String` | Valor por defecto del mensaje de excepción. |
| `mode` | `Mode` | `STATIC`, `DYNAMIC` o `MERGED`. |
| `dataIn` | `DataParamDTO[]` | Parámetros de entrada a extraer. Estructura `{ key, value, defaultValue }`. |
| `dataOut` | `DataParamDTO[]` | Parámetros de salida a extraer. Estructura `{ key, value, defaultValue }`. |
| `dataInOut` | `DataParamDTO[]` | Parámetros comunes de entrada/salida. Estructura `{ key, value, defaultValue }`. |

**Cada `DataParamDTO` usa tres campos:**

| Campo | Descripción |
|---|---|
| `key` | Clave con la que se expondrá el valor (se usa como nombre del campo en la salida). |
| `value` | Expresión a resolver (ruta JSON sobre la firma/response). |
| `defaultValue` | Valor por defecto si la expresión no resuelve. |

Los `DataParamDTO[]` se pueden escribir en forma compacta (`- { key: ..., value: ..., default-value: ... }`) o desglosada. Aquí se usa la forma desglosada para que se vea claro el equivalente en properties:

```yaml
flow-weaver:
  business-logs:
    EXECUTE-PAYMENT:
      correlation-id: CORR-1001
      group: PAYMENTS
      code: EXECUTE-PAYMENT
      description: arg[1]
      default-description: Ejecución de pago bancario
      value: response.message
      default-value: Pago procesado exitosamente
      exception: exception.message
      default-exception: Error en el pago
      mode: MERGED
      data-in:
        - key: clientId
          value: request.clientId
          default-value: "Valor desconocido"
      data-out:
        - key: clientId
          value: request.clientId
          default-value: "Valor desconocido"
        - key: amount
          value: request.amount
          default-value: "0"
      data-in-out:
        - key: currency
          value: request.currency
          default-value: "MXN"
```

Equivalente en `.properties`:

```properties
flow-weaver.business-logs.EXECUTE-PAYMENT.correlation-id=CORR-1001
flow-weaver.business-logs.EXECUTE-PAYMENT.group=PAYMENTS
flow-weaver.business-logs.EXECUTE-PAYMENT.code=EXECUTE-PAYMENT
flow-weaver.business-logs.EXECUTE-PAYMENT.description=arg[1]
flow-weaver.business-logs.EXECUTE-PAYMENT.default-description=Ejecución de pago bancario
flow-weaver.business-logs.EXECUTE-PAYMENT.value=response.message
flow-weaver.business-logs.EXECUTE-PAYMENT.default-value=Pago procesado exitosamente
flow-weaver.business-logs.EXECUTE-PAYMENT.exception=exception.message
flow-weaver.business-logs.EXECUTE-PAYMENT.default-exception=Error en el pago
flow-weaver.business-logs.EXECUTE-PAYMENT.mode=MERGED
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].key=clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].value=request.clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].default-value=Valor desconocido
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].key=clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].value=request.clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].default-value=Valor desconocido
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].key=amount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].value=request.amount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].default-value=0
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].key=currency
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].value=request.currency
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].default-value=MXN
```

### 3.2 Modos: STATIC, DYNAMIC y MERGED

El `mode` puede declararse tanto en la anotación como en esta configuración. Determina el origen de los valores:

| Modo | Comportamiento |
|---|---|
| `STATIC` | Los valores se toman **directamente de la anotación**. El mapa de configuración se ignora. |
| `DYNAMIC` | Los valores se toman **exclusivamente de la configuración** (`business-logs[code]`). Si no existe entrada, no hay datos. |
| `MERGED` | Combina ambos. **La configuración tiene prioridad** sobre la anotación: por cada campo se toma el valor no-vacío de la configuración y, si falta, el de la anotación. Si no hay entrada de configuración, se usan los valores de la anotación. |

En `MERGED`, campos del `DataParamDTO[]` se combinan por su `key`: los `key` presentes en la configuración reemplazan/mezclan a los de la anotación, y los que solo existan en la anotación se conservan.

---

## 4. Audit Trails dinámicos (`flow-weaver.audit-trails`)

Mapa de configuración de los `@AuditTrail`. **La clave es el `code` del `@AuditTrail`** (no el `parentCode`/`flowCode`).

Cada entrada es un `AuditTrailDTO`, que **hereda todos los campos de `BusinessLogDTO`**, más un campo adicional:

| Campo | Tipo | Descripción |
|---|---|---|
| `flowCode` | `String` | Código del flujo de negocio padre (equivale al `parentCode` del `@AuditTrail`). |

Ejemplo completo con los tres arreglos `data-*` desglosados:

```yaml
flow-weaver:
  audit-trails:
    DEBIT-ACCOUNT:
      group: PAYMENTS
      flow-code: EXECUTE-PAYMENT
      code: DEBIT-ACCOUNT
      default-description: Aplicando cargo a cuenta de origen
      default-value: Cargo aplicado correctamente
      mode: MERGED
      data-in:
        - key: account
          value: request.sourceAccount
          default-value: "XXXX-XXXX-XXXX-XXXX"
      data-out:
        - key: operationId
          value: response.operationId
          default-value: "OP-000"
      data-in-out:
        - key: currency
          value: request.currency
          default-value: "MXN"

    CREDIT-ACCOUNT:
      group: PAYMENTS
      flow-code: EXECUTE-PAYMENT
      code: CREDIT-ACCOUNT
      default-description: Aplicando abono a cuenta destino
      default-value: Abono aplicado correctamente
      mode: DYNAMIC
```

Equivalente en `.properties`:

```properties
flow-weaver.audit-trails.DEBIT-ACCOUNT.group=PAYMENTS
flow-weaver.audit-trails.DEBIT-ACCOUNT.flow-code=EXECUTE-PAYMENT
flow-weaver.audit-trails.DEBIT-ACCOUNT.code=DEBIT-ACCOUNT
flow-weaver.audit-trails.DEBIT-ACCOUNT.default-description=Aplicando cargo a cuenta de origen
flow-weaver.audit-trails.DEBIT-ACCOUNT.default-value=Cargo aplicado correctamente
flow-weaver.audit-trails.DEBIT-ACCOUNT.mode=MERGED
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-in[0].key=account
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-in[0].value=request.sourceAccount
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-in[0].default-value=XXXX-XXXX-XXXX-XXXX
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].key=operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].value=response.operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].default-value=OP-000
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-in-out[0].key=currency
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-in-out[0].value=request.currency
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-in-out[0].default-value=MXN

flow-weaver.audit-trails.CREDIT-ACCOUNT.group=PAYMENTS
flow-weaver.audit-trails.CREDIT-ACCOUNT.flow-code=EXECUTE-PAYMENT
flow-weaver.audit-trails.CREDIT-ACCOUNT.code=CREDIT-ACCOUNT
flow-weaver.audit-trails.CREDIT-ACCOUNT.default-description=Aplicando abono a cuenta destino
flow-weaver.audit-trails.CREDIT-ACCOUNT.default-value=Abono aplicado correctamente
flow-weaver.audit-trails.CREDIT-ACCOUNT.mode=DYNAMIC
```

Aplica la misma preferencia de clave que `business-logs`: define un `code` fijo en la anotación si usarás DYNAMIC/MERGED.

---

## 5. Marco de salida (`flow-weaver.frame`)

Configura cómo se imprime el log de resultado que genera la librería (`FrameFormatter`).

### 5.1 Propiedades del frame

| Propiedad | Tipo | Default | Descripción |
|---|---|---|---|
| `output-mode` | `OutputMode` | `DUAL_LINE` | `DUAL_LINE` o `SINGLE_LINE`. |
| `entry-separator` | `String` | `\|` | Separador entre campos. |
| `pair-separator` | `String` | `=` | Separador clave/valor (solo en `SINGLE_LINE`). |
| `skip-nulls` | `boolean` | `false` | Omite campos con valor `null`. |
| `skip-blanks` | `boolean` | `false` | Omite campos vacíos o solo espacios. |
| `excluded-keys` | `List<String>` | `[]` | Claves a excluir de la salida. |
| `show-errors` | `boolean` | `false` | Muestra la sección de errores de resolución (fallback). |

```yaml
flow-weaver:
  frame:
    output-mode: DUAL_LINE
    entry-separator: "|"
    pair-separator: "="
    skip-nulls: false
    skip-blanks: false
    excluded-keys:
      - hostName
      - ipAddress
    show-errors: true
```

Equivalente en `.properties`:

```properties
flow-weaver.frame.output-mode=DUAL_LINE
flow-weaver.frame.entry-separator=|
flow-weaver.frame.pair-separator==
flow-weaver.frame.skip-nulls=false
flow-weaver.frame.skip-blanks=false
flow-weaver.frame.excluded-keys[0]=hostName
flow-weaver.frame.excluded-keys[1]=ipAddress
flow-weaver.frame.show-errors=true
```

Los valores de la tabla son los **defaults**; todas las propiedades son modificables mediante `flow-weaver.frame.*` y puedes omitir las que no quieras cambiar. `pair-separator` solo se aplica en `SINGLE_LINE`: en `DUAL_LINE` se ignora.

### 5.2 Salida DUAL_LINE

Las claves en una línea y los valores en la siguiente, separados por `entry-separator`:

```
request_id|group|code|description|status|result|mode
abc-123|PAYMENTS|EXECUTE-PAYMENT|Pago|SOURCE_SUCCESS|OK|STATIC
```

### 5.3 Salida SINGLE_LINE

Pares `clave=valor` separados por `entry-separator`:

```
request_id=abc-123|group=PAYMENTS|code=EXECUTE-PAYMENT|status=SOURCE_SUCCESS
```

Configuración que produce esa salida:

```yaml
flow-weaver:
  frame:
    output-mode: SINGLE_LINE
    entry-separator: "|"
    pair-separator: "="
```

Equivalente en `.properties`:

```properties
flow-weaver.frame.output-mode=SINGLE_LINE
flow-weaver.frame.entry-separator=|
flow-weaver.frame.pair-separator==
```

> En `SINGLE_LINE`, `entry-separator` y `pair-separator` **deben ser distintos**. Si son iguales, `FrameFormatter` lanza `FlowWeaverException` con estatus `INTERNAL_ERROR` y mensaje `entrySeparator ('...') and pairSeparator ('...') must differ`. `FlowWeaverAspectService` captura esa excepción, registra el error y aplica una **autocorrección**: restituye `output-mode: DUAL_LINE`, `entry-separator: "|"` y `pair-separator: "="`, emite un `WARN` y vuelve a intentar la entrega con la configuración corregida. El flujo de negocio no se rompe.

### 5.4 Ejemplos de exclusión y errores

- **`excluded-keys`**: si agregas, por ejemplo, `hostName` e `ipAddress`, esos campos no se muestran en el frame. Si alguna clave configurada no aparece en el `entries` de una petición, se emite un `WARN` **por clave y por evento** (no hay deduplicación entre peticiones):

  ```
  WARN flow-weaver.frame.excluded-keys contiene 'data_in_total' que no apareció en el frame; verifica el nombre de la clave o si el campo es condicional.
  ```

  Las claves que sí se excluyen no generan aviso. No lanza excepción: la clave ausente simplemente no afecta la salida.
- **`show-errors`**: al activarlo, si alguna expresión no se resolvió (cayó en fallback), se agrega una sección de errores bajo el frame mostrando la clave, el mensaje y las sugerencias de cada resolución fallida. El fallback del handler (`flow-weaver.behavior.print-fallback`) es independiente: fuerza `show-errors=true` con su propio `FlowWeaverFrameProperties` y no toma los valores de este nodo.

---

## 6. Equivalencia con `application.properties`

Todas las propiedades se pueden escribir también en formato `.properties`. Este es un ejemplo corto; la versión completa está en [`flow-weaver-complete.example.properties`](./flow-weaver-complete.example.properties):

```properties
flow-weaver.behavior.max-depth=5
flow-weaver.behavior.max-attempts=3
flow-weaver.behavior.print-fallback=true

flow-weaver.frame.output-mode=DUAL_LINE
flow-weaver.frame.entry-separator=|
flow-weaver.frame.pair-separator==
flow-weaver.frame.skip-nulls=false
flow-weaver.frame.skip-blanks=false
flow-weaver.frame.show-errors=true
flow-weaver.frame.excluded-keys[0]=hostName
flow-weaver.frame.excluded-keys[1]=ipAddress

# BusinessLogs dinámicos
flow-weaver.business-logs.EXECUTE-PAYMENT.correlation-id=CORR-1001
flow-weaver.business-logs.EXECUTE-PAYMENT.group=PAYMENTS
flow-weaver.business-logs.EXECUTE-PAYMENT.code=EXECUTE-PAYMENT
flow-weaver.business-logs.EXECUTE-PAYMENT.description=arg[1]
flow-weaver.business-logs.EXECUTE-PAYMENT.default-description=Ejecución de pago
flow-weaver.business-logs.EXECUTE-PAYMENT.value=response.message
flow-weaver.business-logs.EXECUTE-PAYMENT.default-value=Pago procesado
flow-weaver.business-logs.EXECUTE-PAYMENT.mode=MERGED
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].key=amount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].value=request.amount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].default-value=0
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].key=clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].value=request.clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].default-value=Desconocido
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].key=currency
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].value=request.currency
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].default-value=MXN

# Segundo BusinessLog, sin campos opcionales
flow-weaver.business-logs.VALIDATE-CLIENT.group=PAYMENTS
flow-weaver.business-logs.VALIDATE-CLIENT.code=VALIDATE-CLIENT
flow-weaver.business-logs.VALIDATE-CLIENT.default-value=Cliente validado
flow-weaver.business-logs.VALIDATE-CLIENT.mode=DYNAMIC

# AuditTrails dinámicos
flow-weaver.audit-trails.DEBIT-ACCOUNT.group=PAYMENTS
flow-weaver.audit-trails.DEBIT-ACCOUNT.flow-code=EXECUTE-PAYMENT
flow-weaver.audit-trails.DEBIT-ACCOUNT.code=DEBIT-ACCOUNT
flow-weaver.audit-trails.DEBIT-ACCOUNT.default-description=Aplicando cargo
flow-weaver.audit-trails.DEBIT-ACCOUNT.mode=MERGED
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].key=operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].value=response.operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].default-value=OP-000
```
