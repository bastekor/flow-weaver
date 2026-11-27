package mx.bastekor.flowweaver.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.FlowWeaverRootConfig;
import mx.bastekor.flowweaver.config.FrameConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.dto.AuditTrailDTO;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.mapper.RequestDTOMapper;
import mx.bastekor.flowweaver.util.FrameExtractor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.StatusEnum.EXTERNAL_FAILURE;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_SUCCESS;
import static mx.bastekor.flowweaver.mapper.SafeSnapshotMapper.toMethodSnapshot;
import static mx.bastekor.flowweaver.util.Util.getDuration;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;


@Slf4j
@Service
@RequiredArgsConstructor
public class FlowWeaverAspectService implements IFlowWeaverAspectService {

    /**
     * 3 intentos por default, hasta está versión, no configurable
     */
    private static final int MAX_RECOVERIES = 3;
    private static final String ERROR_MESSAGE = "Error '{}' no manejado, message={}";

    private final FrameConfig frameConfig;
    private final FrameExtractor frameExtractor;
    private final RequestDTOMapper requestDTOMapper;
    private final FlowWeaverRootConfig flowWeaverRootConfig;
    private final FlowWeaverResultHandler flowWeaverResultHandler;

    @Override
    @Async("flowWeaverExecutor")
    public void processBusinessLog(final BusinessLogContainer businessLogContainer) {
        final String methodDuration = businessLogContainer.getDuration();
        this.sendHandler(methodDuration, businessLogContainer);
    }

    @Override
    @Async("flowWeaverExecutor")
    public void processAuditTrail(final AuditTrailContainer auditTrailContainer) {
        final String methodDuration = auditTrailContainer.getDuration();
        this.sendHandler(methodDuration, auditTrailContainer);
    }

    private void sendHandler(final String methodDuration, final Object object) {
        final Instant start = Instant.now();

        final FlowWeaverResponse rs = new FlowWeaverResponse();
        final Map<String, Object> defaultFields = new HashMap<>();
        defaultFields.put(PROCESS_STATUS, INTERNAL_SUCCESS);

        this.fillFlowWeaverResponse(object, rs, defaultFields);
        Map<String, Object> fields = frameExtractor.extract(rs.getRequestDTO(), flowWeaverRootConfig.getMaxDepth());
        fields.putAll(defaultFields);

        rs.setFields(fields);
        rs.setMethodSnapshotDTO(toMethodSnapshot(rs.getMethodSignature(), rs.getMethodResponse(), methodDuration));

        boolean bool = true;
        int count = 0;

        while (bool && count <= MAX_RECOVERIES) {
            rs.setMappedDuration(getDuration(start, Instant.now())); // Duración del mapeo de datos...
            try {
                flowWeaverResultHandler.handle(rs);
                bool = false;
            } catch (FlowWeaverException e) {
                count++;
                log.error("Error :: {}, message={}", e.getStatus(), e.getMessage());
                fields.put(PROCESS_STATUS, e.getStatus());

                if (e.getStatus().equals(INTERNAL_ERROR)) {
                    if (e.getMessage().contains("entrySeparator ('")) {
                        frameConfig.setOutputMode(DUAL_LINE);
                        frameConfig.setEntrySeparator("|");
                        frameConfig.setPairSeparator("=");
                        log.warn("Autocorrección del frameConfig: separadores idénticos no válidos en SINGLE_LINE; se restituye outputMode={}, entrySeparator='{}', pairSeparator='{}'", DUAL_LINE, "|", "=");
                    } else {
                        final String message = "Notificar a soporte (solo sí 'INTERNAL_ERROR' no fue lanzada por implementador) para tratamiento y/o corrección del error.";
                        log.error(ERROR_MESSAGE, INTERNAL_ERROR, message, e);
                        bool = false;
                    }
                } else if (e.getStatus().equals(EXTERNAL_FAILURE)) {
                    // Al no saber como procesar data de un externo en FlowWeaverException, se deja que pase por los "n" reintentos
                    // esperando que el implementador programe su corrección de comportamiento.
                    log.error(ERROR_MESSAGE, e.getStatus(), "Intento de corrección '" + count + "' por implementación 'personalizada'.", e);
                } else {
                    // No vamos a manejar los demás enums (SOURCE_SUCCESS, SOURCE_FAILURE, INTERNAL_SUCCESS, EXTERNAL_SUCCESS)
                    log.error(ERROR_MESSAGE, e.getStatus(), e.getMessage(), e);
                    bool = false;
                }
            } catch (Exception ex) {
                /*
                Deberíamos de tener una implementación (método fallback) en la interfaz para sí o si generar "trazabilidad"
                de por lo menos lo que flow-weaver logra obtener como registro y ver como manejamos errores/excepciones
                 */
                log.error("Error '¡DESCONOCIDO#ALERTA!'... Error type={}, message={}", ex.getClass().getSimpleName(), ex.getMessage(), ex);
                bool = false; // Si es fallback se deja en true
            }
        }

        if (bool) {
            log.error("Se agotaron los '{}' reintentos; no se pudo invocar al FlowWeaverResultHandler.", MAX_RECOVERIES);
        }
    }

    private void fillFlowWeaverResponse(final Object object, final FlowWeaverResponse rs, final Map<String, Object> fields) {

        if (object instanceof BusinessLogContainer container) {
            rs.setMethodSignature(container.getExitSignature());
            rs.setMethodResponse(container.getResponse());
            rs.setAnnotationDTO(requestDTOMapper.resolveBusinessLog(container));
            // Puede ser null en caso de que no logre mapear la anotación o más probable aún, la "configuración".
            if (rs.getAnnotationDTO() == null) {
                fields.put(PROCESS_STATUS, INTERNAL_ERROR);
                rs.setRequestDTO(requestDTOMapper.defaultRequestDTO());
            } else {
                rs.setRequestDTO(requestDTOMapper.build(container, rs.getAnnotationDTO()));
            }
        }

        if (object instanceof AuditTrailContainer container) {
            rs.setMethodSignature(defaultIfBlank(container.getEntrySignature(), container.getExitSignature()));
            rs.setMethodResponse(container.getResponse());
            rs.setAnnotationDTO(requestDTOMapper.resolveAuditTrail(container));
            // Puede ser null en caso de que no logre mapear la anotación o más probable aún, la configuración.
            if (rs.getAnnotationDTO() == null) {
                fields.put(PROCESS_STATUS, INTERNAL_ERROR);
                rs.setRequestDTO(requestDTOMapper.defaultRequestDTO());
            } else {
                rs.setRequestDTO(requestDTOMapper.build(container, (AuditTrailDTO) rs.getAnnotationDTO()));
            }
        }
    }
}