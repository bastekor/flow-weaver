package mx.bastekor.flowweaver.enums;

import lombok.AllArgsConstructor;

@AllArgsConstructor
public enum StatusEnum {
    SOURCE_SUCCESS, // implementación anotada, flujo correcto (o eso se espera)
    SOURCE_FAILURE, // Implementación anotada, flujo fallo (o se lanza exception "custom")
    INTERNAL_SUCCESS, // Implementación interna, flujo correcto (resolución completa)
    INTERNAL_ERROR, // Implementación interna, flujo con error (algo esta erroneo(fallo humano) corregible)
    EXTERNAL_SUCCESS, // Implementación externa, flujo correcto (lógica "custom" funciona tal cual se imagino)
    EXTERNAL_FAILURE // Implementación externa, flujo fallo (solución alternativa y/o final, desición por negocio)
}