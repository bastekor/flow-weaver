package mx.bastekor.flowweaver.handler;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.FrameConfig;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.util.FrameFormatter;
import org.springframework.stereotype.Component;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static org.apache.commons.lang3.StringUtils.LF;
import static org.springframework.util.CollectionUtils.isEmpty;

@Slf4j
@Component
@AllArgsConstructor
public class LoggingFlowWeaverResultHandler implements FlowWeaverResultHandler {

    private final FrameConfig frameConfig;
    private final FrameFormatter frameFormatter;

    @Override
    public void handle(final FlowWeaverResponse rs) throws FlowWeaverException {

        rs.getFields().put("methodDuration", rs.getMethodSnapshotDTO() == null ? null : rs.getMethodSnapshotDTO().getMethodDuration());
        rs.getFields().put("mappedDuration", rs.getMappedDuration());

        // Podemos validar si el proceso fallo (siempre viene la llave)...
        String process = rs.getFields().get(PROCESS_STATUS).toString();

        // Único posible error, puede retornar el formateo FlowWeaverException#INTERNAL_ERROR cuando se duplican separadores
        final String frame = frameFormatter.format(rs.getFields(), frameConfig);

        final String hashTag = "#".repeat(50);
        final String enDash = "-".repeat(50);
        final String requestId = "%s|%s|%s".formatted(rs.getRequestDTO().getId(), rs.getRequestDTO().getGroup(), rs.getRequestDTO().getCode());

        /*
         - Flow Weaver Result(uuid|groupCode|code)...
        ##################################################
        keyA|keyB|keyC
        valueA|valueB|valueC
        --------------------------------------------------
         - Flow Weaver Errors(uuid|groupCode|code)...
            * key=keyA, message=messageB
                - suggestion=suggestion1
                - suggestion=suggestionN
        ##################################################
         */

        StringBuilder sb = new StringBuilder();
        sb.append(LF).append(hashTag).append(LF).append(" - Flow Weaver Result").append("(").append(requestId).append(")").append(LF);
        sb.append(frame).append(LF);
        if (frameConfig.isShowErrors() && !isEmpty(rs.getRequestDTO().getResolutions())) {
            sb.append(enDash).append(LF).append(" - Flow Weaver Errors").append("(").append(requestId).append(")").append(LF);
            rs.getRequestDTO().getResolutions().entrySet()
                    .stream()
                    .filter(entry -> entry.getValue().getError() != null)
                    .forEach(entry -> {
                        final ResolutionError error = entry.getValue().getError();
                        sb.append("\t * key=").append(entry.getKey()).append(", message=").append(error.getMessage()).append(LF);
                        error.getSuggestions().forEach(suggestion -> sb.append("\t\t - suggestion=").append(suggestion).append(LF));
                    });
        }
        sb.append(hashTag);
        log.info(sb.toString());
    }
}