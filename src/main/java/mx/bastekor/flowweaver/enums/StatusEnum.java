package mx.bastekor.flowweaver.enums;

import lombok.AllArgsConstructor;

@AllArgsConstructor
public enum StatusEnum {
    SOURCE_SUCCESS, // implementación anotada, flujo correcto (o eso se espera)
    SOURCE_FAILURE, // Implementación anotada, flujo fallo (fallo humano o fallo lógico[negocio])
    INTERNAL_SUCCESS, // Implementación interna, flujo correcto (resolución completa)
    INTERNAL_ERROR, // Implementación interna, flujo con error (algo esta erroneo(fallo humano) corregible)
    EXTERNAL_SUCCESS, // Implementación externa, flujo correcto (lógica "custom" funciona tal cual se imagino)
    EXTERNAL_FAILURE, // Implementación externa, flujo fallo (fallo humano o fallo lógico[negocio]). Solución alternativa y/o final, desición por negocio.
    EXTERNAL_ERROR // Implementación externa, flujo con error (algo esta erroneo(fallo humano) corregible en implementación custom)
}