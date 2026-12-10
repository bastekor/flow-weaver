# flow-weaver

Librería de **Spring Boot auto-configurable** para trazabilidad funcional y auditoría. Permite registrar bitácoras de negocio (`@BusinessLog`) y pistas de auditoría (`@AuditTrail`) de forma declarativa mediante anotaciones y AOP, con soporte de expresiones dinámicas sobre la firma de los métodos.

- **Java 17** · **Spring Boot 3.5.x** · **Maven**

---

## Documentación

| Documento | Contenido |
|---|---|
| [`docs/GUIA-USO.md`](./docs/GUIA-USO.md) | **Guía de uso**: integración, anotaciones (`@BusinessLog`, `@AuditTrail`, `@DataParam`), modos, sintaxis de expresiones y contexto. |
| [`docs/CONFIGURACION.md`](./docs/CONFIGURACION.md) | Todas las propiedades configurables (`flow-weaver.*`): business-logs, audit-trails, frame y behavior (`max-depth`, `max-attempts`, `print-fallback`). Incluye [`application.example.yml`](./docs/application.example.yml). |
| [`docs/flow-weaver-complete.example.yml`](./docs/flow-weaver-complete.example.yml) | Estructura completa en YAML, con todos los nodos y los `data-*` desglosados. Trae el encabezado para renombrarlo e importarlo desde una aplicación ya montada. |
| [`docs/flow-weaver-complete.example.properties`](./docs/flow-weaver-complete.example.properties) | El mismo contrato completo en `.properties`, con arreglos indexados y el encabezado de integración equivalente. |
| [`docs/PERSONALIZACION.md`](./docs/PERSONALIZACION.md) | Punto de extensión `FlowWeaverResultHandler`: cómo personalizar la salida del log. |
| [`docs/EJEMPLOS.md`](./docs/EJEMPLOS.md) | Ejemplos de uso, contrato de configuración por nodos y cómo importar un archivo de configuración extra sin contaminar `application.yml`. |

---

## Uso rápido

Agrega la dependencia y anota un método:

```xml
<dependency>
    <groupId>mx.bastekor</groupId>
    <artifactId>flow-weaver</artifactId>
    <version>2.0.0.RELEASE</version>
</dependency>
```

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

Al ejecutarse, se emite (por defecto en consola, de forma asíncrona) el log de resultado con el código, descripción, estado, resultado y los datos extraídos. Consulta la [guía de uso](./docs/GUIA-USO.md) para los detalles completos.

> **Migración desde 1.x — `2.0.0.RELEASE`:** esta versión rompe el contrato anterior. No se conservan alias de compatibilidad.
>
> | Antes (`1.x`) | Ahora (`2.0.0.RELEASE`) |
> |---|---|
> | `@AuditTrail(parentCode = ...)` | `@AuditTrail(businessLogCode = ...)` |
> | `flow-weaver.audit-trails.<code>.flow-code` | `flow-weaver.audit-trails.<code>.business-log-code` |
> | `AuditTrailDTO.flowCode` | `AuditTrailDTO.businessLogCode` |
> | `getFlowCode()` / `setFlowCode()` | `getBusinessLogCode()` / `setBusinessLogCode()` |
> | `AuditTrailContainer.getParentCode()` / `setParentCode()` | `getBusinessLogCode()` / `setBusinessLogCode()` |

---

## Características

- **Auto-configuración**: solo con agregar el JAR al `pom.xml` la librería se activa (aspecto, executor asíncrono y handler por defecto).
- **Anotaciones** `@BusinessLog`, `@AuditTrail` y `@DataParam`.
- **Modos** `STATIC`, `DYNAMIC` y `MERGED` para combinar anotación y configuración.
- **Expresiones** sobre la firma JSON del método (`ExpressionResolver`) con fallback por defecto y sugerencias de resolución.
- **Contexto** por ejecución: 1 `correlationId`, N `BusinessLog` hermanos y N `AuditTrail` por BL, con propagación a hilos asíncronos (`AsyncConfig`).
- **Extensible**: implementa `FlowWeaverResultHandler` para personalizar la salida ([`PERSONALIZACION.md`](./docs/PERSONALIZACION.md)).
