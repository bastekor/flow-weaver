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
    /* Tiempo que duro el mapeo de los datos durante la interrupcion */
    private String mappedDuration;
    /* Objeto con la firma del metodo anotado */
    private MethodSnapshotDTO<?> methodSnapshotDTO;
    /* DTO de las anotaciones BusinessLog y AuditTrail */
    private BusinessLogDTO annotationDTO;
    /* DTO con el resultado final del proceso de datos */
    private RequestDTO requestDTO;
    /*
    En primer instancia hace el aplanado del objeto RequestDTO, pero este
    soporta aún más, como en el caso del methodDuration y mappedDuration.
    En "teoría" este es el objeto que deberán de usar los implementadores
    para facilitarles el uso, pero se complementa con los demás objetos.
     */
    private Map<String, Object> fields;
}