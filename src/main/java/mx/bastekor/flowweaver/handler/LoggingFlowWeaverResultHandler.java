package mx.bastekor.flowweaver.handler;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.util.FrameFormatter;
import mx.bastekor.flowweaver.util.Util;
import org.springframework.stereotype.Component;

import java.util.Map;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;

@Slf4j
@Component
@AllArgsConstructor
public class LoggingFlowWeaverResultHandler implements FlowWeaverResultHandler {

    private final FlowWeaverFrameProperties frameProperties;
    private final FrameFormatter frameFormatter;

    @Override
    public void handle(final FlowWeaverResponse rs) throws FlowWeaverException {

        rs.getFields().put("methodDuration", rs.getMethodSnapshotDTO() == null ? null : rs.getMethodSnapshotDTO().getMethodDuration());
        rs.getFields().put("mappedDuration", rs.getMappedDuration());

        final String key = "%s|%s|%s".formatted(rs.getRequestDTO().getId(), rs.getRequestDTO().getGroup(), rs.getRequestDTO().getCode());
        final String frame = this.getFrame(rs.getFields());
        final String loggingMessage = Util.printFormatOfTheResult(
                key, frame, frameProperties.isShowErrors(), rs.getRequestDTO().getResolutions());
        log.info(loggingMessage);
    }

    /**
     * Método encargado de realizar el 'aplanado' de datos obtenidos durante el proceso de ejecución
     *
     * @param fields Mapa Objetos procesados en ejecución
     * @return Cadena de texto formateada con valores de {@code FlowWeaverFrameProperties}
     * @throws FlowWeaverException Error a lanzar únicamente si se asigna el mismo valor a los separadores en la
     *                             configuración 'flow-weaver.frame.<b>[entry-separator | pair-separator]</b>'
     *                             cuándo 'flow-weaver.frame.output-mode' sea <b>SINGLE_LINE</b>.
     */
    private String getFrame(final Map<String, Object> fields) throws FlowWeaverException {
        try {
            return frameFormatter.format(fields, frameProperties);
        } catch (FlowWeaverException e) {
            // Retorno a valores por default...
            frameProperties.setOutputMode(DUAL_LINE);
            frameProperties.setEntrySeparator("|");
            frameProperties.setPairSeparator("=");
            throw e;
        }
    }
}