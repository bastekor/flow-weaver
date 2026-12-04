package mx.bastekor.flowweaver.handler;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.util.FlowWeaverTemplateResolver;
import org.springframework.stereotype.Component;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;

@Slf4j
@Component
@AllArgsConstructor
public class LoggingFlowWeaverResultHandler implements FlowWeaverResultHandler {

    private final FlowWeaverFrameProperties frameProperties;
    private final FlowWeaverTemplateResolver templateResolver;

    @Override
    public void handle(final FlowWeaverResponse rs) throws FlowWeaverException {
        final String key = "%s|%s|%s".formatted(rs.getRequestDTO().getId(), rs.getRequestDTO().getGroup(), rs.getRequestDTO().getCode());
        try {
            this.templateResolver.resolve(
                    key,
                    rs.getFields(),
                    rs.getRequestDTO().getResolutions(),
                    this.frameProperties)
                    .forEach(log::info);
        } catch (FlowWeaverException e) {
            // Retorno a valores por default, intento solventado manualmente...
            this.frameProperties.setOutputMode(DUAL_LINE);
            this.frameProperties.setEntrySeparator("|");
            this.frameProperties.setPairSeparator("=");
            throw e;
        }
    }
}
