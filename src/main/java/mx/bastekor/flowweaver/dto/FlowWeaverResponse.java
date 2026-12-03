package mx.bastekor.flowweaver.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.util.Map;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class FlowWeaverResponse {
    /* Firma del metodo anotado en JSON */
    private String methodSignature;
    /* Respuesta del metodo anotado en JSON */
    private String methodResponse;
    /* Tiempo que duro el mapeo de los datos durante la intercepción */
    private String mappedDuration;
    /* Objeto con la firma del metodo anotado */
    private MethodSnapshotDTO<?> methodSnapshotDTO;
    /* DTO de las anotaciones BusinessLog y AuditTrail */
    private BusinessLogDTO annotationDTO;
    /* DTO con el resultado final del proceso de datos */
    private RequestDTO requestDTO;
    /*
    Este objeto es comodín para el implmentador, por parte de la librería se agregan los siguientes valores:
    * process_status - Representa el estado del flujo interno de la ejecución
    * method_duration - Representación del tiempo que demoró el método anotado en ejecutarse.
    * origin_thread_name - Nombre del hilo que originó el proceso.
    * intercepted_thread_name - Nombre del hilo que intercepto el proceso.
    * mapped_duration - Representación del tiempo que demoró el proceso de mapeo de datos internamente en la librería.
    * Aplanado del objeto requestDTO respetando el nombre de sus propiedades y/o el valor en anotaciones @JsonProperty.
    Nota: Los valores entregados (resueltos por la lógica interna) son llaves con formato "snake_camel"
     */
    private Map<String, Object> fields;
}