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
  - [5.4 Salida LOG_FMT](#54-salida-log_fmt)
  - [5.5 Salida ERROR_DIAG](#55-salida-error_diag)
  - [5.6 Salida JSON_LINE](#56-salida-json_line)
  - [5.7 Ejemplos de exclusión y errores](#57-ejemplos-de-exclusión-y-errores)
  - [5.8 Exclusión por grupo de datos](#58-exclusión-por-grupo-de-datos)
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

**Comportamiento de reintento:**

- Un reintento solo ocurre si el handler lanza una `FlowWeaverException` **recuperable**.
- La librería no repara fallos externos: vuelve a invocar el **mismo handler** con el mismo `FlowWeaverResponse`.
- Para que el siguiente intento sea útil, la implementación custom debe corregir o ajustar la causa durante el intento fallido (o dejar el estado listo). Si no lo hace, el mismo fallo se repetirá hasta agotar los intentos.
- Excepción interna de la librería: la autocorrección de separadores idénticos en modo `SINGLE_LINE`.
- Si el handler no implementa reparación, `max-attempts: 1` evita reintentos inútiles.
- Al agotar los intentos o ante fallo no recuperable, se registra el error y se emite la traza de fallback según `print-fallback`; el flujo de negocio no se interrumpe.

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
| `key` | Clave con la que se expondrá el valor. Se usa **literal**: no se convierte a snake_case ni se normaliza de ninguna forma. |
| `value` | Expresión a resolver (ruta JSON sobre la firma/response). |
| `defaultValue` | Valor por defecto si la expresión no resuelve. |

**Cómo se forma la key final del `DataParam`:**

| Lista | Key final en `fields` | Ejemplo con `key: userId` |
|---|---|---|
| `data-in` | `data_in_` + `key` | `data_in_userId` |
| `data-out` | `data_out_` + `key` | `data_out_userId` |
| `data-in-out` | `data_in_out_` + `key` | `data_in_out_userId` |

> La key se conserva tal como se escribió. Si usas camelCase en `key`, la key final del frame también llevará camelCase en el sufijo. Para excluirla con `flow-weaver.frame.excluded-keys`, debes usar la key final completa, por ejemplo `data_out_userId`; `userId` o `data_out_user_id` no coinciden.

Los `DataParamDTO[]` se pueden escribir en forma compacta (`- { key: ..., value: ..., default-value: ... }`) o desglosada. Aquí se usa la forma desglosada para que se vea claro el equivalente en properties:

```yaml
flow-weaver:
  business-logs:
    EXECUTE-PAYMENT:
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

Mapa de configuración de los `@AuditTrail`. **La clave es el `code` del `@AuditTrail`** (no el `businessLogCode`).

Cada entrada es un `AuditTrailDTO`, que **hereda todos los campos de `BusinessLogDTO`**, más un campo adicional:

| Campo | Tipo | Descripción |
|---|---|---|
| `businessLogCode` | `String` | Código del `@BusinessLog` al que se vincula el `@AuditTrail`. Homólogo de `@AuditTrail.businessLogCode`; en propiedades se escribe `business-log-code`. |

Ejemplo completo con los tres arreglos `data-*` desglosados:

```yaml
flow-weaver:
  audit-trails:
    DEBIT-ACCOUNT:
      group: PAYMENTS
      business-log-code: EXECUTE-PAYMENT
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
      business-log-code: EXECUTE-PAYMENT
      code: CREDIT-ACCOUNT
      default-description: Aplicando abono a cuenta destino
      default-value: Abono aplicado correctamente
      mode: DYNAMIC
```

Equivalente en `.properties`:

```properties
flow-weaver.audit-trails.DEBIT-ACCOUNT.group=PAYMENTS
flow-weaver.audit-trails.DEBIT-ACCOUNT.business-log-code=EXECUTE-PAYMENT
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
flow-weaver.audit-trails.CREDIT-ACCOUNT.business-log-code=EXECUTE-PAYMENT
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
| `output-mode` | `OutputMode` | `DUAL_LINE` | `DUAL_LINE`, `SINGLE_LINE`, `LOG_FMT`, `ERROR_DIAG` o `JSON_LINE`. |
| `entry-separator` | `String` | `\|` | Separador entre campos (`DUAL_LINE` y `SINGLE_LINE`). Se ignora en `LOG_FMT`, `ERROR_DIAG` y `JSON_LINE`. |
| `pair-separator` | `String` | `=` | Separador clave/valor (solo en `SINGLE_LINE`). Se ignora en `LOG_FMT`, `ERROR_DIAG` y `JSON_LINE`. |
| `skip-nulls` | `boolean` | `false` | Omite campos con valor `null`. No afecta vacíos ni espacios. |
| `skip-blanks` | `boolean` | `false` | Omite valores vacíos o de solo espacios. Conserva los `null`; para quitarlos usa `skip-nulls` o `skip-nulls-and-blanks`. |
| `skip-nulls-and-blanks` | `boolean` | `false` | Omite `null`, vacíos y solo espacios en una sola pasada. Si está activo, tiene precedencia sobre `skip-nulls` y `skip-blanks`. |
| `excluded-keys` | `List<String>` | `[]` | Claves finales exactas a excluir de la salida. |
| `exclude-data-in-keys` | `List<String>` | `[]` | Sufijos de `dataIn` a excluir. La librería antepone `data_in_` a cada entrada. |
| `exclude-data-out-keys` | `List<String>` | `[]` | Sufijos de `dataOut` a excluir. La librería antepone `data_out_` a cada entrada. |
| `exclude-data-in-out-keys` | `List<String>` | `[]` | Sufijos de `dataInOut` a excluir. La librería antepone `data_in_out_` a cada entrada. |
| `show-errors` | `boolean` | `false` | Muestra los errores de resolución: sección de errores en `DUAL_LINE`/`SINGLE_LINE`, líneas de error en `LOG_FMT` y diagnóstico en `ERROR_DIAG`/`JSON_LINE`. Sin la bandera, `ERROR_DIAG` lista todas las resoluciones y `JSON_LINE` omite `errors`/`errorCount`. |

```yaml
flow-weaver:
  frame:
    output-mode: DUAL_LINE
    entry-separator: "|"
    pair-separator: "="
    skip-nulls: false
    skip-blanks: false
    skip-nulls-and-blanks: false
    excluded-keys:
      - host_name
      - ip_address
    exclude-data-in-keys:
      - amount
    exclude-data-out-keys:
      - clientId
    exclude-data-in-out-keys:
      - currency
    show-errors: true
```

Equivalente en `.properties`:

```properties
flow-weaver.frame.output-mode=DUAL_LINE
flow-weaver.frame.entry-separator=|
flow-weaver.frame.pair-separator==
flow-weaver.frame.skip-nulls=false
flow-weaver.frame.skip-blanks=false
flow-weaver.frame.skip-nulls-and-blanks=false
flow-weaver.frame.excluded-keys[0]=host_name
flow-weaver.frame.excluded-keys[1]=ip_address
flow-weaver.frame.exclude-data-in-keys[0]=amount
flow-weaver.frame.exclude-data-out-keys[0]=clientId
flow-weaver.frame.exclude-data-in-out-keys[0]=currency
flow-weaver.frame.show-errors=true
```

Los valores de la tabla son los **defaults**; todas las propiedades son modificables mediante `flow-weaver.frame.*` y puedes omitir las que no quieras cambiar. `pair-separator` solo se aplica en `SINGLE_LINE`: en `DUAL_LINE` se ignora.

### 5.2 Salida DUAL_LINE

Las claves en una línea y los valores en la siguiente, separados por `entry-separator`:

```
fw_request_id|group|code|description|status|result|mode
abc-123|PAYMENTS|EXECUTE-PAYMENT|Pago|SOURCE_SUCCESS|OK|STATIC
```

### 5.3 Salida SINGLE_LINE

Pares `clave=valor` separados por `entry-separator`:

```
fw_request_id=abc-123|group=PAYMENTS|code=EXECUTE-PAYMENT|status=SOURCE_SUCCESS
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

### 5.4 Salida LOG_FMT

Pares `clave=valor` separados por un espacio, sin banner y sin `entry-separator` ni `pair-separator`:

```yaml
flow-weaver:
  frame:
    output-mode: LOG_FMT
    show-errors: true
```

```properties
flow-weaver.frame.output-mode=LOG_FMT
flow-weaver.frame.show-errors=true
```

```text
msg="flow-weaver result" fw_request_id=abc-123 process_status=INTERNAL_SUCCESS method_duration=4ms description="Pago procesado"
msg="flow-weaver error" key=data_in_amount message="No se encontró la ruta response.amount" suggestion_0="Verifica la ruta en @DataParam"
```

- Se emite **una línea por evento**: 1 línea de resultado y, con `show-errors=true`, 1 línea por resolución fallida. Cada línea se registra con `log.info` independiente.
- `msg="flow-weaver result"` y `msg="flow-weaver error"` son fijos.
- Los pares del frame van después de `msg` en el orden que tenga el mapa (no hay ordenamiento).
- En las líneas de error se incluyen `key`, `message` y `suggestion_N` solo cuando hay sugerencias.
- Los filtros (`excluded-keys`, listas por grupo y `skip-*`) se aplican igual que en los otros modos; lo que queda del frame es lo que se formatea.
- Llaves y valores `null`, vacíos o de solo espacios se dejan explícitos y entre comillas: `"null"=v`, `key=""`, `key=" "`. Los valores con espacios, `"`, `\` o `=` también se citan y se escapan.

### 5.5 Salida ERROR_DIAG

Un solo banner con la línea de resultado de `LOG_FMT` y el diagnóstico agrupado por entrada (`jsonReq`) y salida (`jsonRes`):

```yaml
flow-weaver:
  frame:
    output-mode: ERROR_DIAG
    show-errors: true
```

```properties
flow-weaver.frame.output-mode=ERROR_DIAG
flow-weaver.frame.show-errors=true
```

```text
##################################################
 - Flow Weaver Result(ID|GROUP|CODE) [3]
msg="flow-weaver result" fw_request_id=abc-123 group=PAYMENTS code=EXECUTE-PAYMENT process_status=INTERNAL_SUCCESS
--------------------------------------------------
 - Flow Weaver Errors(ID|GROUP|CODE) [2]
snapshot(jsonReq): {"_fields":{"amount":10,"clientId":"C1"}}
	 * [1] key=data_in_amount, fieldState=ABSENT
		 rootScope=_fields
		 expression=amount
		 suggested=amount
		 value=null
		 fallback=true
		 duration=1ms
		 resolvedPath=amount
		 # - error.message="No se encontró la ruta amount"
		 # - error.suggestion_0="Verifica la ruta en @DataParam"
snapshot(jsonRes): {"response":{"id":1}}
	 * [2] key=result, fieldValue=1
		 rootScope=null
		 expression=response.id
		 suggested=id
		 value=1
		 fallback=false
		 duration=2ms
		 resolvedPath=response.id
		 # - error.message="Valor fuera de rango"
##################################################
```

- La **línea de resultado** es idéntica a `LOG_FMT`: `msg="flow-weaver result"` seguido de los pares del frame. Los filtros (`excluded-keys`, listas por grupo y `skip-*`) se aplican solo a esa línea, nunca al listado de resoluciones.
- `[N]` en `Flow Weaver Result(...)` es la cantidad de `fields` renderizados **después de filtros**. `[E]` en `Flow Weaver Errors(...)` es la cantidad de resoluciones con `error != null`.
- Las resoluciones se agrupan por la raíz de la expresión: `response.*` y `exception.*` van a `snapshot(jsonRes)` (salida); cualquier otra expresión va a `snapshot(jsonReq)` (entrada).
- El `snapshot` se imprime **una sola vez por grupo**. Los bloques se numeran de forma consecutiva entre ambos grupos y se ordenan por `key`.
- Con `show-errors=true` y errores, se listan **solo las resoluciones con `error != null`** y cada bloque agrega `# - error.message` y `# - error.suggestion_N`. Con `show-errors=true` y sin errores, el encabezado `Flow Weaver Errors(...)` aparece con `[0]` y se listan todas las resoluciones sin las líneas `# - error.*`.
- Con `show-errors=false` se listan todas las resoluciones, sin encabezado `Flow Weaver Errors(...)` y sin las líneas `# - error.*`.
- Cada bloque incluye `key`, `fieldValue` cuando hay valor o `fieldState=ABSENT` cuando es `null`, y el resto de `ResolutionResult` (`rootScope`, `expression`, `suggested`, `value`, `fallback`, `duration`, `resolvedPath`). No hay truncamiento.
- No se usan `entry-separator` ni `pair-separator`.
- El banner completo se registra con **un solo `log.info`**; conserva sus saltos de línea internos, pero no genera un evento por proceso.

### 5.6 Salida JSON_LINE

Una sola línea JSON compacta con el frame filtrado y, si `show-errors=true`, las resoluciones agrupadas por entrada (`jsonReq`) y salida (`jsonRes`). Está pensado para consumidores que solo escriben logs y no persisten el resultado; no es el payload de métricas ni de auditoría.

```yaml
flow-weaver:
  frame:
    output-mode: JSON_LINE
    show-errors: true
```

```properties
flow-weaver.frame.output-mode=JSON_LINE
flow-weaver.frame.show-errors=true
```

```json
{"msg":"flow-weaver result","key":"ID|GROUP|CODE","fieldCount":5,"fields":{"fw_request_id":"abc-123","group":"PAYMENTS","code":"EXECUTE-PAYMENT","process_status":"INTERNAL_SUCCESS","data_in_currency":"MXN"},"errorCount":2,"errors":{"jsonReq":{"snapshot":"{\"_fields\":{\"amount\":10,\"clientId\":\"C1\"}}","resolutions":[{"n":1,"key":"data_in_amount","rootScope":"_fields","expression":"amount","suggested":"amount","value":null,"fallback":true,"duration":"1ms","resolvedPath":"amount","error":{"message":"No se encontró la ruta amount","suggestions":["Verifica la ruta en @DataParam"]}}]},"jsonRes":{"snapshot":"{\"response\":{\"id\":1}}","resolutions":[{"n":2,"key":"result","rootScope":null,"expression":"response.id","suggested":"id","value":"1","fallback":false,"duration":"2ms","resolvedPath":"response.id","error":{"message":"Valor fuera de rango","suggestions":[]}}}}}
```

- `msg`, `key`, `fieldCount` y `fields` son la base. `msg` es fijo; `key` conserva el formato `id|group|code`.
- `fields` contiene las mismas entradas filtradas que `LOG_FMT` (`excluded-keys`, listas por grupo y `skip-*`). `fieldCount` es el número de entradas después de filtros. No se serializa el `RequestDTO` crudo ni las resoluciones dentro de `fields`.
- `errors` es un objeto con las llaves `jsonReq` y `jsonRes`. Cada llave contiene `snapshot` y `resolutions`.
- `snapshot` es el string crudo de `methodSignature` o `methodResponse`, sin parsear. Se serializa como valor string, así que Jackson lo escapa: `"snapshot":"{\"_fields\":...}"`.
- `resolutions` contiene los campos de `ResolutionResult` sin `fieldState` ni `fieldValue`; `value: null` ya representa la ausencia. Cada item lleva `n`, `key`, `rootScope`, `expression`, `suggested`, `value`, `fallback`, `duration`, `resolvedPath` y, solo cuando aplica, `error.message` y `error.suggestions`.
- `n` es consecutivo entre ambos grupos: primero `jsonReq`, después `jsonRes`, y dentro de cada grupo se ordena por `key`.
- `snapshot` se emite una sola vez por grupo: el primer valor no nulo de las resoluciones listadas.
- Si un grupo no tiene resoluciones, su llave se omite. Por ejemplo, si solo hay resoluciones de entrada, `errors` solo contiene `jsonReq`.
- `errorCount` es la cantidad de resoluciones con `error != null`.

Matriz de `show-errors`:

| `show-errors` | ¿Hay errores? | Salida |
|---|---|---|
| `false` | — | Solo `msg`, `key`, `fieldCount` y `fields`. Sin `errorCount` ni `errors`. |
| `true` | Sí | `errorCount` con el total y `errors` solo con las resoluciones fallidas y su bloque `error`. |
| `true` | No | `errorCount: 0` y `errors` con **todas** las resoluciones, sin bloque `error`. Si no hay resoluciones, `errors` queda como `{}`. |

- Los `null` se conservan explícitos (`rootScope: null`, `value: null`, `snapshot: null`). El mapper no usa `NON_NULL`.
- La salida no lleva espacios estructurales, saltos de línea, retornos de carro ni tabulaciones. Los que aparezcan dentro de un valor o de un `snapshot` se escapan como parte del string.
- `excluded-keys` y las listas por grupo filtran solo `fields`. Una resolución fallida de una key excluida sigue apareciendo en `errors`.
- El mensaje completo se registra con **un solo `log.info`**.

### 5.7 Ejemplos de exclusión y errores

- **`excluded-keys`**: si agregas, por ejemplo, `host_name` e `ip_address`, esos campos no se muestran en el frame. La comparación es **exacta, sensible a mayúsculas** y se hace contra la key final ya aplanada. No hay normalización ni inferencia de prefijos.

  **Cómo obtener la key final:**

  | Origen | Key final | Filtro correcto |
  |---|---|---|
  | Campo del `RequestDTO` con `@JsonProperty("fw_request_id")` | `fw_request_id` | `fw_request_id` |
  | `@DataParam(key = "userId")` en `data-out` | `data_out_userId` | `data_out_userId` |
  | `@DataParam(key = "userId")` en `data-in-out` | `data_in_out_userId` | `data_in_out_userId` |
  | POJO externo procesado con `FrameExtractor`, campo `customerId` sin `@JsonProperty` | `customerId` | `customerId` |
  | POJO externo con `@JsonProperty("customer_id")` | `customer_id` | `customer_id` |

  Ejemplo de configuración para excluir un `@DataParam` declarado en camelCase:

  ```yaml
  flow-weaver:
    frame:
      excluded-keys:
        - data_out_userId
  ```

  ```properties
  flow-weaver.frame.excluded-keys[0]=data_out_userId
  ```

  Configurar `userId` no excluye nada: el frame contiene `data_out_userId`, así que la clave configurada no aparece y se emite el `WARN`. Lo mismo ocurre si se configura `data_out_user_id` para una key declarada como `userId`.

  Si alguna clave configurada no aparece en el `entries` de una petición, se emite un `WARN` **por clave y por evento** (no hay deduplicación entre peticiones):

  ```
  WARN flow-weaver.frame.excluded-keys contiene 'data_in_total' que no apareció en el frame; verifica el nombre de la clave o si el campo es condicional.
  ```

  Las claves que sí se excluyen no generan aviso. No lanza excepción: la clave ausente simplemente no afecta la salida.

  **Importante:** `excluded-keys` filtra solo el frame (`fields`). No filtra `requestDTO.getResolutions()`, así que una key excluida puede seguir apareciendo en la sección de errores o en las resoluciones de `ERROR_DIAG`/`JSON_LINE`.

  Para keys dinámicas de `dataIn`, `dataOut` y `dataInOut`, usa las listas por grupo de la sección 5.8.
- **`show-errors`**: al activarlo, si alguna expresión no se resolvió (cayó en fallback), se agrega una sección de errores bajo el frame mostrando la clave, el mensaje y las sugerencias de cada resolución fallida. El fallback del handler (`flow-weaver.behavior.print-fallback`) es independiente: fuerza `show-errors=true` con su propio `FlowWeaverFrameProperties` y no toma los valores de este nodo.

### 5.8 Exclusión por grupo de datos

`excluded-keys` sirve para claves exactas, pero las datas son dinámicas: cada `@DataParam` produce una key distinta. Para eso existen tres listas que se aplican por grupo:

| Propiedad | Prefijo interno | Entrada | Key final excluida |
|---|---|---|---|
| `exclude-data-in-keys` | `data_in_` | `amount` | `data_in_amount` |
| `exclude-data-out-keys` | `data_out_` | `clientId` | `data_out_clientId` |
| `exclude-data-in-out-keys` | `data_in_out_` | `currency` | `data_in_out_currency` |

**La entrada es solo el sufijo**, nunca la key final. La librería antepone el prefijo fijo del grupo. Además, la entrada se usa **literal**, igual que en `@DataParam`:

| Anotación | Entrada correcta | No funciona |
|---|---|---|
| `@DataParam(key = "userId")` en `dataOut` | `userId` | `user_id`, `data_out_userId` |
| `@DataParam(key = "clientId")` en `dataInOut` | `clientId` | `client_id`, `data_in_out_clientId` |

```yaml
flow-weaver:
  frame:
    exclude-data-in-keys:
      - amount
    exclude-data-out-keys:
      - clientId
    exclude-data-in-out-keys:
      - currency
```

```properties
flow-weaver.frame.exclude-data-in-keys[0]=amount
flow-weaver.frame.exclude-data-out-keys[0]=clientId
flow-weaver.frame.exclude-data-in-out-keys[0]=currency
```

Reglas:

1. **Cada lista toca solo su grupo.** `exclude-data-in-keys` con `amount` excluye `data_in_amount`; no toca `data_out_amount` ni `data_in_out_amount`.
2. **La key padre no se excluye con estas listas.** `data_in`, `data_out` y `data_in_out` siguen apareciendo. Para quitarlas usa `excluded-keys` con la key exacta.
3. **Los `WARN` son iguales a `excluded-keys`.** Si una entrada no aparece en el frame, se emite un aviso por entrada y por evento, mostrando la entrada original y la key final:

   ```
   WARN flow-weaver.frame.exclude-data-in-keys contiene 'userId' (key final 'data_in_userId') que no apareció en el frame; verifica el nombre de la clave o si el campo es condicional.
   ```

4. **Solo filtran el frame.** No filtran `requestDTO.getResolutions()` ni la sección de errores.
5. **Se combinan con `excluded-keys`.** La unión de todas las claves configuradas es la que se excluye; si una misma key aparece en más de una lista, se avisa una sola vez.

> Caso ambiguo del esquema plano: una key de `dataIn` que empiece con `out_` (por ejemplo `out_currency`) produce `data_in_out_currency`, la misma key que un `dataInOut` con `currency`. La librería no puede distinguirlas; la entrada se aplica a la key final resultante.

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
flow-weaver.frame.skip-nulls-and-blanks=false
flow-weaver.frame.show-errors=true
flow-weaver.frame.excluded-keys[0]=host_name
flow-weaver.frame.excluded-keys[1]=ip_address
flow-weaver.frame.exclude-data-in-keys[0]=amount
flow-weaver.frame.exclude-data-out-keys[0]=clientId
flow-weaver.frame.exclude-data-in-out-keys[0]=currency

# BusinessLogs dinámicos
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
flow-weaver.audit-trails.DEBIT-ACCOUNT.business-log-code=EXECUTE-PAYMENT
flow-weaver.audit-trails.DEBIT-ACCOUNT.code=DEBIT-ACCOUNT
flow-weaver.audit-trails.DEBIT-ACCOUNT.default-description=Aplicando cargo
flow-weaver.audit-trails.DEBIT-ACCOUNT.mode=MERGED
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].key=operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].value=response.operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].default-value=OP-000
```
