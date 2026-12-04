package mx.bastekor.flowweaver.util;

import lombok.RequiredArgsConstructor;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.OutputMode.LOG_FMT;
import static org.apache.commons.lang3.StringUtils.LF;
import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * Compone la salida final del log: el banner de los modos de línea y las
 * líneas independientes de {@code LOG_FMT}. Delega el formato del frame a
 * {@link FrameFormatter}.
 */
@Component
@RequiredArgsConstructor
public class FlowWeaverTemplateResolver {

    private static final String HASH_TAG = "#".repeat(50);
    private static final String EN_DASH = "-".repeat(50);

    private final FrameFormatter frameFormatter;

    public List<String> resolve(final String key,
                                final Map<String, Object> fields,
                                final Map<String, ResolutionResult> resolutions,
                                final FlowWeaverFrameProperties properties) {
        if (properties.getOutputMode() == LOG_FMT) {
            return this.frameFormatter.formatLogFmt(fields, resolutions, properties);
        }

        final String frame = properties.getOutputMode() == DUAL_LINE
                ? this.frameFormatter.formatDualLine(fields, properties)
                : this.frameFormatter.formatSingleLine(fields, properties);

        return List.of(this.banner(key, frame, properties.isShowErrors(), resolutions));
    }

    private String banner(final String key,
                          final String frame,
                          final boolean isShowErrors,
                          final Map<String, ResolutionResult> resolutions) {
        /*
         - Flow Weaver Result(key[uuid|group|code])...
        ##################################################
        << - DUAL_LINE - >>
        keyA|keyB|keyC
        valueA|valueB|valueC

        << - SINGLE_LINE - >> Ej.[entry-separator="|", pair-separator="="]
        keyA=valueA|keyB=valueB|keyC=valueC
        --------------------------------------------------
         - Flow Weaver Errors(uuid|group|code)...
            * key=keyA, message=messageB
                - suggestion=suggestion1
                - suggestion=suggestionN
        ##################################################
         */

        StringBuilder sb = new StringBuilder();
        sb.append(LF).append(HASH_TAG).append(LF);
        sb.append(" - Flow Weaver Result").append("(").append(key).append(")").append(LF);
        sb.append(frame).append(LF);
        if (isShowErrors && !isEmpty(resolutions)) {
            sb.append(EN_DASH).append(LF);
            sb.append(" - Flow Weaver Errors").append("(").append(key).append(")").append(LF);
            resolutions.entrySet()
                    .stream()
                    .filter(entry -> entry.getValue().getError() != null)
                    .forEach(entry -> {
                        final ResolutionError error = entry.getValue().getError();
                        sb.append("\t * key=").append(entry.getKey()).append(", message=").append(error.getMessage()).append(LF);
                        if (error.getSuggestions() != null) {
                            error.getSuggestions().forEach(value -> sb.append("\t\t - suggestion=").append(value).append(LF));
                        }
                    });
        }
        sb.append(HASH_TAG);
        return sb.toString();
    }
}
