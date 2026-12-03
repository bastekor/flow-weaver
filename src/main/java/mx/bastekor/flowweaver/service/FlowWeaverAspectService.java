package mx.bastekor.flowweaver.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.properties.FlowWeaverBehaviorProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.dto.AuditTrailDTO;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.MethodSnapshotDTO;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.mapper.RequestDTOMapper;
import mx.bastekor.flowweaver.util.FrameExtractor;
import mx.bastekor.flowweaver.util.FrameFormatter;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.INTERCEPTED_THREAD_NAME;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.MAPPED_DURATION;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.METHOD_DURATION;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.ORIGIN_THREAD_NAME;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.StatusEnum.EXTERNAL_ERROR;
import static mx.bastekor.flowweaver.enums.StatusEnum.EXTERNAL_FAILURE;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_SUCCESS;
import static mx.bastekor.flowweaver.mapper.SafeSnapshotMapper.toMethodSnapshot;
import static mx.bastekor.flowweaver.util.Util.getDuration;
import static mx.bastekor.flowweaver.util.Util.printFormatOfTheResult;
import static org.apache.commons.lang3.StringUtils.defaultIfBlank;


@Slf4j
@Service
@RequiredArgsConstructor
public class FlowWeaverAspectService implements IFlowWeaverAspectService {

    private static final String ERROR_MESSAGE = "Error '{}' no manejado, message={}";

    private final FrameFormatter frameFormatter;
    private final FrameExtractor frameExtractor;
    private final RequestDTOMapper requestDTOMapper;
    private final FlowWeaverBehaviorProperties behaviorProperties;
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
        this.fillFlowWeaverResponse(object, rs, methodDuration);
        boolean bool = true;
        int count = 1;

        while (bool && count <= behaviorProperties.getMaxAttempts()) {
            rs.setMappedDuration(getDuration(start, Instant.now())); // Duración del mapeo de datos interno...
            rs.getFields().put(MAPPED_DURATION, rs.getMappedDuration());
            try {
                flowWeaverResultHandler.handle(rs);
                bool = false;
            } catch (FlowWeaverException e) {
                log.warn("Intento '{}' fallido; status='{}', message={}", count, e.getStatus(), e.getMessage());
                count++;

                final StatusEnum failureStatus = e.getStatus();
                if (INTERNAL_ERROR.equals(failureStatus)) {
                    if (e.isRecoverable() && e.getMessage() != null && e.getMessage().contains("entrySeparator ('")) { // únicamente propia de la librería
                        // La corrección se hizo en LoggingFlowWeaverResultHandler para demostración de correcciones en implementación
                        log.warn("Autocorrección del frameProperties: separadores idénticos no válidos en SINGLE_LINE; se restituye outputMode={}, entrySeparator='{}', pairSeparator='{}'", DUAL_LINE, "|", "=");
                    } else {
                        rs.getFields().put(PROCESS_STATUS, failureStatus);
                        final String message = "Notificar a soporte (solo sí 'INTERNAL_ERROR' no fue lanzado por implementador) para tratamiento y/o corrección del error.";
                        log.error(ERROR_MESSAGE, failureStatus, message, e);
                        this.printLoggingFallback(rs);
                        bool = false;
                    }
                } else if (EXTERNAL_FAILURE.equals(failureStatus) || EXTERNAL_ERROR.equals(failureStatus)) {
                    if (e.isRecoverable()) {
                        log.warn("Autocorrección (esperada) de implementación personalizada. Intento '{}' ejecutado...", count);
                    } else {
                        rs.getFields().put(PROCESS_STATUS, failureStatus);
                        log.error(ERROR_MESSAGE, failureStatus, e.getMessage(), e);
                        this.printLoggingFallback(rs);
                        bool = false;
                    }
                } else {
                    rs.getFields().put(PROCESS_STATUS, failureStatus);
                    log.error("El status('{}') no es posible de procesar porque no forma parte de los estados a validar", e.getStatus(), e);
                    this.printLoggingFallback(rs);
                    bool = false;
                }
            } catch (Exception ex) {
                rs.getFields().put(PROCESS_STATUS, EXTERNAL_ERROR);
                log.error(ERROR_MESSAGE, "¡DESCONOCIDO#ALERTA! - Exception(" + ex.getClass().getSimpleName() + ")", ex.getMessage(), ex);
                this.printLoggingFallback(rs);
                bool = false;
            }
        }

        if (bool) {
            log.error("Se agotaron los '{}' intentos; no se pudo invocar al FlowWeaverResultHandler.", behaviorProperties.getMaxAttempts());
            this.printLoggingFallback(rs);
        }
    }

    private void fillFlowWeaverResponse(final Object object, final FlowWeaverResponse rs, final String methodDuration) {

        final Map<String, Object> fields = new LinkedHashMap<>();
        fields.put(PROCESS_STATUS, INTERNAL_SUCCESS);

        if (object instanceof BusinessLogContainer container) {

            this.fillWithContainer(container.getExitSignature(), container.getResponse(), container.getOriginThreadName(),
                    container.getInterceptedThreadName(), methodDuration, rs, fields);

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

            this.fillWithContainer(defaultIfBlank(container.getEntrySignature(), container.getExitSignature()), container.getResponse(),
                    container.getOriginThreadName(), container.getInterceptedThreadName(), methodDuration, rs, fields);

            rs.setAnnotationDTO(requestDTOMapper.resolveAuditTrail(container));
            // Puede ser null en caso de que no logre mapear la anotación o más probable aún, la configuración.
            if (rs.getAnnotationDTO() == null) {
                fields.put(PROCESS_STATUS, INTERNAL_ERROR);
                rs.setRequestDTO(requestDTOMapper.defaultRequestDTO());
            } else {
                rs.setRequestDTO(requestDTOMapper.build(container, (AuditTrailDTO) rs.getAnnotationDTO()));
            }
        }

        // Se agrega aplanado de requestDTO
        fields.putAll(frameExtractor.extract(rs.getRequestDTO(), behaviorProperties.getMaxDepth()));
        rs.setFields(fields);
    }

    private void fillWithContainer(final String signature,
                                   final String response,
                                   final String originThreadName,
                                   final String interceptedThreadName,
                                   final String methodDuration,
                                   final FlowWeaverResponse rs,
                                   final Map<String, Object> fields) {

        fields.put(METHOD_DURATION, methodDuration);
        fields.put(ORIGIN_THREAD_NAME, originThreadName);
        fields.put(INTERCEPTED_THREAD_NAME, interceptedThreadName);

        MethodSnapshotDTO<?> methodSnapshot = toMethodSnapshot(signature, response, methodDuration);
        methodSnapshot.setOriginThreadName(originThreadName);
        methodSnapshot.setInterceptedThreadName(interceptedThreadName);

        rs.setMethodSnapshotDTO(methodSnapshot);
        rs.setMethodSignature(signature);
        rs.setMethodResponse(response);
    }

    /**
     * Emite la traza por default solo si la propiedad
     * {@code flow-weaver.behavior.print-fallback} está activa.
     * Esto aplica únicamente (en teoria) para implementaciones personalizadas.
     *
     * @param rs Objeto con los valores "resueltos" finales.
     */
    private void printLoggingFallback(final FlowWeaverResponse rs) {
        if (behaviorProperties.isPrintFallback()) {
            final FlowWeaverFrameProperties framePropertiesDefault = new FlowWeaverFrameProperties();
            framePropertiesDefault.setShowErrors(true);
            // Aquí ya no se da la exception por mismo valor en los separadores
            final String frame = frameFormatter.format(rs.getFields(), framePropertiesDefault);
            final String key = "%s|%s|%s".formatted(rs.getRequestDTO().getId(), rs.getRequestDTO().getGroup(), rs.getRequestDTO().getCode());
            log.info(printFormatOfTheResult(key, frame, true, rs.getRequestDTO().getResolutions()));
        }
    }
}