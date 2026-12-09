# Ejemplos de uso de flow-weaver

Este documento reúne ejemplos prácticos y el **contrato de configuración explicado solo por nodos**. Para el detalle de cada propiedad hoja, consulta [`CONFIGURACION.md`](./CONFIGURACION.md); para personalizar el destino del resultado, consulta [`PERSONALIZACION.md`](./PERSONALIZACION.md). La estructura completa en ambos formatos está en [`flow-weaver-complete.example.yml`](./flow-weaver-complete.example.yml) y [`flow-weaver-complete.example.properties`](./flow-weaver-complete.example.properties).

---

## Índice

- [1. Contrato de configuración por nodos](#1-contrato-de-configuración-por-nodos)
- [2. Ejemplo mínimo](#2-ejemplo-mínimo)
- [3. Anotaciones en el método](#3-anotaciones-en-el-método)
- [4. Configuración dinámica por `code`](#4-configuración-dinámica-por-code)
  - [4.1 Cómo se ven los `key` de `data-*` en `fields`](#41-cómo-se-ven-los-key-de-data--en-fields)
- [5. Formato de salida del frame](#5-formato-de-salida-del-frame)
- [6. Archivo de configuración extra (sin contaminar `application.yml`)](#6-archivo-de-configuración-extra-sin-contaminar-applicationyml)
- [7. Handler personalizado](#7-handler-personalizado)

---

## 1. Contrato de configuración por nodos

La raíz es `flow-weaver`. Debajo viven tres niveles: **negocio**, **logs** y **comportamiento**. Por ahora el contrato se describe únicamente a nivel de nodos:

```yaml
flow-weaver:                  # nodo raíz
  business-logs: {}           # negocio: definiciones dinámicas de @BusinessLog
  audit-trails: {}            # negocio: definiciones dinámicas de @AuditTrail
  frame: {}                   # logs: formato de salida del resultado
  behavior: {}                # comportamiento: profundidad, intentos y fallback ante fallos
```

En `.properties` no existe el equivalente literal a `{}`; se omite el nodo hasta que tengas valores. Plantilla de partida:

```properties
# flow-weaver.business-logs.<CODE>.group=PAYMENTS
# flow-weaver.business-logs.<CODE>.code=<CODE>
# flow-weaver.audit-trails.<CODE>.group=PAYMENTS
# flow-weaver.audit-trails.<CODE>.code=<CODE>
# flow-weaver.frame.output-mode=DUAL_LINE
# flow-weaver.behavior.max-depth=3
```

| Nodo | Nivel | Quién lo consume | Para qué sirve |
|---|---|---|---|
| `flow-weaver` | Raíz | `FlowWeaverRootProperties` | Contenedor de los demás nodos y mapas de negocio. |
| `flow-weaver.business-logs` | Negocio | `FlowWeaverRootProperties` → `RequestDTOMapper` | Resolver `@BusinessLog` en modo `DYNAMIC` / `MERGED`, indexado por `code`. |
| `flow-weaver.audit-trails` | Negocio | `FlowWeaverRootProperties` → `RequestDTOMapper` | Resolver `@AuditTrail` en modo `DYNAMIC` / `MERGED`, indexado por `code`. |
| `flow-weaver.frame` | Logs | `FlowWeaverFrameProperties` → `FrameFormatter` → `LoggingFlowWeaverResultHandler` | Definir cómo se imprime el frame y si se muestra la sección de errores. |
| `flow-weaver.behavior` | Comportamiento | `FlowWeaverBehaviorProperties` → `FlowWeaverAspect` / `FlowWeaverAspectService` | Limitar el anidamiento de la firma, el número de intentos y decidir si se imprime la traza por default ante fallos sin recuperación. |

Los mapas vacíos son válidos: si no hay entrada para un `code`, la librería cae al DTO declarado en la anotación. Los valores no declarados en `frame` o `behavior` toman sus defaults.

---

## 2. Ejemplo mínimo

Sin configurar nada, la librería ya emite el log con `frame` en `DUAL_LINE` (separadores `|` y `=`), `behavior` con profundidad `3`, `3` intentos y fallback activo. Si quieres dejar explícitos los nodos:

```yaml
flow-weaver:
  business-logs: {}
  audit-trails: {}
  frame: {}
  behavior: {}
```

Equivalente mínimo en `.properties` (todo son defaults, así que también puedes no escribir nada):

```properties
flow-weaver.frame.output-mode=DUAL_LINE
flow-weaver.frame.entry-separator=|
flow-weaver.frame.pair-separator==
flow-weaver.behavior.max-depth=3
flow-weaver.behavior.max-attempts=3
flow-weaver.behavior.print-fallback=true
```

---

## 3. Anotaciones en el método

```java
@BusinessLog(
        group = "PAYMENTS",
        code = "EXECUTE-PAYMENT",
        defaultValue = "Pago procesado exitosamente",
        dataOut = {
                @DataParam(key = "clientId", value = "request.clientId", defaultValue = "Desconocido")
        }
)
public PaymentResponse pay(PaymentRequest request, String message) {
    // ... lógica de negocio
}
```

Un `@AuditTrail` asociado al mismo flujo:

```java
@AuditTrail(
        group = "PAYMENTS",
        businessLogCode = "EXECUTE-PAYMENT",
        code = "DEBIT-ACCOUNT",
        defaultDescription = "Aplicando cargo a cuenta de origen",
        defaultValue = "Cargo aplicado correctamente"
)
public void debit(PaymentRequest request) {
    // ... lógica de auditoría
}
```

El resultado se emite de forma asíncrona, con marcadores fijos que permiten filtrar en cualquier visor de texto:

```
 - Flow Weaver Result(<id>|<group>|<code>)
...

 - Flow Weaver Errors(<id>|<group>|<code>)   (solo con show-errors y resoluciones con error)
```

---

## 4. Configuración dinámica por `code`

Cuando el modo es `DYNAMIC` o `MERGED`, la clave del mapa debe coincidir con el `code` de la anotación:

Los `DataParamDTO[]` aceptan la forma compacta `- { key: ..., value: ..., default-value: ... }`; aquí se desglosan para que el equivalente en properties sea evidente:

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
      mode: MERGED
      data-in:
        - key: amount
          value: request.amount
          default-value: "0"
      data-out:
        - key: clientId
          value: request.clientId
          default-value: "Desconocido"
        - key: account
          value: request.sourceAccount
          default-value: "XXXX-XXXX-XXXX-XXXX"
      data-in-out:
        - key: currency
          value: request.currency
          default-value: "MXN"

    VALIDATE-CLIENT:
      group: PAYMENTS
      code: VALIDATE-CLIENT
      default-description: Validando identidad del cliente
      default-value: Cliente validado correctamente
      mode: DYNAMIC

  audit-trails:
    DEBIT-ACCOUNT:
      group: PAYMENTS
      business-log-code: EXECUTE-PAYMENT
      code: DEBIT-ACCOUNT
      default-description: Aplicando cargo a cuenta de origen
      default-value: Cargo aplicado correctamente
      mode: MERGED
      data-out:
        - key: operationId
          value: response.operationId
          default-value: "OP-000"
```

Equivalente en `.properties`:

```properties
flow-weaver.business-logs.EXECUTE-PAYMENT.group=PAYMENTS
flow-weaver.business-logs.EXECUTE-PAYMENT.code=EXECUTE-PAYMENT
flow-weaver.business-logs.EXECUTE-PAYMENT.description=arg[1]
flow-weaver.business-logs.EXECUTE-PAYMENT.default-description=Ejecución de pago bancario
flow-weaver.business-logs.EXECUTE-PAYMENT.value=response.message
flow-weaver.business-logs.EXECUTE-PAYMENT.default-value=Pago procesado exitosamente
flow-weaver.business-logs.EXECUTE-PAYMENT.mode=MERGED
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].key=amount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].value=request.amount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in[0].default-value=0
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].key=clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].value=request.clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].default-value=Desconocido
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].key=account
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].value=request.sourceAccount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].default-value=XXXX-XXXX-XXXX-XXXX
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].key=currency
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].value=request.currency
flow-weaver.business-logs.EXECUTE-PAYMENT.data-in-out[0].default-value=MXN

flow-weaver.business-logs.VALIDATE-CLIENT.group=PAYMENTS
flow-weaver.business-logs.VALIDATE-CLIENT.code=VALIDATE-CLIENT
flow-weaver.business-logs.VALIDATE-CLIENT.default-description=Validando identidad del cliente
flow-weaver.business-logs.VALIDATE-CLIENT.default-value=Cliente validado correctamente
flow-weaver.business-logs.VALIDATE-CLIENT.mode=DYNAMIC

flow-weaver.audit-trails.DEBIT-ACCOUNT.group=PAYMENTS
flow-weaver.audit-trails.DEBIT-ACCOUNT.business-log-code=EXECUTE-PAYMENT
flow-weaver.audit-trails.DEBIT-ACCOUNT.code=DEBIT-ACCOUNT
flow-weaver.audit-trails.DEBIT-ACCOUNT.default-description=Aplicando cargo a cuenta de origen
flow-weaver.audit-trails.DEBIT-ACCOUNT.default-value=Cargo aplicado correctamente
flow-weaver.audit-trails.DEBIT-ACCOUNT.mode=MERGED
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].key=operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].value=response.operationId
flow-weaver.audit-trails.DEBIT-ACCOUNT.data-out[0].default-value=OP-000
```

En `STATIC` estos mapas se ignoran. Si usas DYNAMIC/MERGED, define siempre un `code` fijo en la anotación: sin él se genera un `BL#...` aleatorio y la configuración dinámica no puede encontrarse.

### 4.1 Cómo se ven los `key` de `data-*` en `fields`

Los `key` de `data-in`, `data-out` y `data-in-out` se usan literales. El ejemplo anterior produce estas keys en el frame:

```text
data_in_amount
data_out_clientId
data_out_account
data_in_out_currency
data_out_operationId
```

No se convierten a snake_case: `clientId` sigue siendo `clientId` y `operationId` sigue siendo `operationId`. Tampoco se elimina el prefijo de la lista (`data_in_`, `data_out_`, `data_in_out_`).

Por eso, para excluirlas, el filtro debe usar la key final completa y exacta:

```yaml
flow-weaver:
  frame:
    excluded-keys:
      - data_out_clientId
      - data_in_out_currency
```

```properties
flow-weaver.frame.excluded-keys[0]=data_out_clientId
flow-weaver.frame.excluded-keys[1]=data_in_out_currency
```

Configurar `clientId`, `client_id` o `data-out-clientId` no coincide y genera un `WARN` de clave ausente. La sección de errores no se filtra con `excluded-keys`.

También puedes usar la lista del grupo, que antepone el prefijo automáticamente. La entrada es el sufijo literal, sin prefijo:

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

Eso excluye `data_in_amount`, `data_out_clientId` y `data_in_out_currency`. No toca las claves padre `data_in`, `data_out` ni `data_in_out`; para esas usa `excluded-keys`.

---

## 5. Formato de salida del frame

`DUAL_LINE` (default): claves en una línea y valores en la siguiente, separados por `entry-separator`.

```
fw_request_id|group|code|description|status|result|mode
abc-123|PAYMENTS|EXECUTE-PAYMENT|Pago|SOURCE_SUCCESS|OK|STATIC
```

`SINGLE_LINE`: pares `clave=valor` separados por `entry-separator`.

```yaml
flow-weaver:
  frame:
    output-mode: SINGLE_LINE
    entry-separator: "|"
    pair-separator: "="
```

```properties
flow-weaver.frame.output-mode=SINGLE_LINE
flow-weaver.frame.entry-separator=|
flow-weaver.frame.pair-separator==
```

```
fw_request_id=abc-123|group=PAYMENTS|code=EXECUTE-PAYMENT|status=SOURCE_SUCCESS
```

Si `entry-separator` y `pair-separator` son iguales en `SINGLE_LINE`, se lanza `FlowWeaverException` con estatus `INTERNAL_ERROR`; el servicio lo captura, avisa con un `WARN` y restituye `DUAL_LINE` con `|` y `=`. En `DUAL_LINE`, `pair-separator` se ignora.

`LOG_FMT`: una línea logfmt con los pares del frame, sin banner:

```
msg="flow-weaver result" fw_request_id=abc-123 status=SOURCE_SUCCESS
```

`ERROR_DIAG`: un solo banner con la línea de resultado de `LOG_FMT` y el listado de resoluciones agrupado por entrada/salida (`jsonReq`/`jsonRes`), con el `snapshot` una sola vez por grupo. Con `show-errors=true` solo se listan las resoluciones con error y se agregan `error.message` y `error.suggestion_N`. El detalle está en [`CONFIGURACION.md`](./CONFIGURACION.md#55-salida-error_diag).

`JSON_LINE`: una sola línea JSON compacta con el frame filtrado y, si `show-errors=true`, `errors.jsonReq` y `errors.jsonRes` con `snapshot` y `resolutions`. `snapshot` es el string crudo de la firma o respuesta, sin parsear. El detalle está en [`CONFIGURACION.md`](./CONFIGURACION.md#56-salida-json_line).

Si excluyes claves y alguna configurada no aparece en el `entries` de la petición, se emite un `WARN` por clave y por evento (sin deduplicación entre peticiones). Las claves que sí se excluyen no avisan:

```yaml
flow-weaver:
  frame:
    excluded-keys:
      - host_name
      - ip_address
    show-errors: true
```

```properties
flow-weaver.frame.excluded-keys[0]=host_name
flow-weaver.frame.excluded-keys[1]=ip_address
flow-weaver.frame.show-errors=true
```

Para valores vacíos o `null`:

```yaml
flow-weaver:
  frame:
    skip-nulls: false       # quita solo null
    skip-blanks: false      # quita "" y "   ", conserva null
    skip-nulls-and-blanks: false  # quita ambos; si está activo, ignora los dos anteriores
```

La precedencia es: si `skip-nulls-and-blanks` está activo, `skip-nulls` y `skip-blanks` quedan descartados. Si no, cada uno aplica por separado.

---

## 6. Archivo de configuración extra (sin contaminar `application.yml`)

Puedes mantener `application.yml` o `application.properties` solo con la configuración de tu aplicación y poner todo `flow-weaver.*` en un archivo propio, importado por Spring Boot. Renómbralo a placer; aquí se usa `flow-weaver.*` como ejemplo.

### Variante YAML

```text
src/main/resources/
├── application.yml     # solo configuración de la app
└── flow-weaver.yml     # exclusivamente flow-weaver.*
```

`application.yml`:

```yaml
spring:
  application:
    name: mi-servicio
  config:
    import: classpath:flow-weaver.yml
```

`flow-weaver.yml`:

```yaml
flow-weaver:
  business-logs:
    EXECUTE-PAYMENT:
      group: PAYMENTS
      code: EXECUTE-PAYMENT
      mode: MERGED
      data-out:
        - key: clientId
          value: request.clientId
          default-value: "Desconocido"
        - key: account
          value: request.sourceAccount
          default-value: "XXXX-XXXX-XXXX-XXXX"
  audit-trails: {}
  frame:
    output-mode: SINGLE_LINE
    entry-separator: "|"
    pair-separator: "="
    show-errors: true
  behavior:
    max-depth: 5
    max-attempts: 5
    print-fallback: true
```

### Variante properties

```text
src/main/resources/
├── application.properties   # solo configuración de la app
└── flow-weaver.properties   # exclusivamente flow-weaver.*
```

`application.properties`:

```properties
spring.application.name=mi-servicio
spring.config.import=classpath:flow-weaver.properties
```

`flow-weaver.properties`:

```properties
flow-weaver.business-logs.EXECUTE-PAYMENT.group=PAYMENTS
flow-weaver.business-logs.EXECUTE-PAYMENT.code=EXECUTE-PAYMENT
flow-weaver.business-logs.EXECUTE-PAYMENT.mode=MERGED
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].key=clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].value=request.clientId
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].default-value=Desconocido
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].key=account
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].value=request.sourceAccount
flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[1].default-value=XXXX-XXXX-XXXX-XXXX
flow-weaver.frame.output-mode=SINGLE_LINE
flow-weaver.frame.entry-separator=|
flow-weaver.frame.pair-separator==
flow-weaver.frame.show-errors=true
flow-weaver.behavior.max-depth=5
flow-weaver.behavior.max-attempts=5
flow-weaver.behavior.print-fallback=true
```

Notas:

- `spring.config.import` está disponible en Spring Boot 3.5 (la versión que usa la librería). Si el archivo puede no existir, usa `spring.config.import=optional:classpath:flow-weaver.properties` o `spring.config.import: optional:classpath:flow-weaver.yml`.
- Un mismo `application.yml` también puede importar el archivo `.properties`, y un `application.properties` puede importar el archivo `.yml`; usa el formato que prefieras.
- Alternativa: `spring.config.additional-location=classpath:flow-weaver.properties` agrega el archivo sin reemplazar las ubicaciones por defecto. En cambio, `spring.config.location` sí las reemplaza.
- También puedes apuntar a un archivo fuera del classpath: `spring.config.import=file:./config/flow-weaver.properties`.
- Si una propiedad existe tanto en el archivo de la aplicación como en el importado, prevalece la del documento importador.
- Para la estructura completa en ambos formatos, usa [`flow-weaver-complete.example.yml`](./flow-weaver-complete.example.yml) y [`flow-weaver-complete.example.properties`](./flow-weaver-complete.example.properties).

---

## 7. Handler personalizado

Cuando necesites otro destino que no sea el log por consola, define tu propio bean. Lee la firma completa, los datos disponibles y el contrato de estatus en [`PERSONALIZACION.md`](./PERSONALIZACION.md):

```java
@Component
public class MyResultHandler implements FlowWeaverResultHandler {
    @Override
    public void handle(FlowWeaverResponse rs) throws FlowWeaverException {
        // rs.getRequestDTO(), rs.getFields(), rs.getMappedDuration(), ...
    }
}
```

Spring usa automáticamente ese bean en lugar de `LoggingFlowWeaverResultHandler` gracias a `@ConditionalOnMissingBean(FlowWeaverResultHandler.class)`.

Si tu handler falla sin recuperación o agota los intentos, el servicio emite la traza por default según `flow-weaver.behavior.print-fallback` (default `true`). Esa traza no usa `flow-weaver.frame.*`: fuerza `show-errors=true` y separadores por defecto.

Para desactivarla:

```yaml
flow-weaver:
  behavior:
    print-fallback: false
```

```properties
flow-weaver.behavior.print-fallback=false
```

Los `WARN`/`ERROR` del fallo se siguen registrando; solo se suprime la traza default.
