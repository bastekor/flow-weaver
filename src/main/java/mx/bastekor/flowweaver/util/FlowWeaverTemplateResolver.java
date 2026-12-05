package mx.bastekor.flowweaver.util;

import lombok.RequiredArgsConstructor;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.OutputMode.ERROR_DIAG;
import static mx.bastekor.flowweaver.enums.OutputMode.LOG_FMT;
import static org.apache.commons.lang3.StringUtils.LF;
import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * Compone la salida final del log: el banner de los modos de línea, las
 * líneas independientes de {@code LOG_FMT} y el diagnóstico de errores de
 * {@code ERROR_DIAG}. Delega el formato del frame a {@link FrameFormatter}.
 */
@Component
@RequiredArgsConstructor
public class FlowWeaverTemplateResolver {

    private static final String HASH_TAG = "#".repeat(50);
    private static final String EN_DASH = "-".repeat(50);
    private static final String INPUT_GROUP = "jsonReq";
    private static final String OUTPUT_GROUP = "jsonRes";

    private final FrameFormatter frameFormatter;

    public List<String> resolve(final String key,
                                final Map<String, Object> fields,
                                final Map<String, ResolutionResult> resolutions,
                                final FlowWeaverFrameProperties properties) {
        if (properties.getOutputMode() == LOG_FMT) {
            return this.frameFormatter.formatLogFmt(fields, resolutions, properties);
        }
        if (properties.getOutputMode() == ERROR_DIAG) {
            return List.of(this.errorDiagBanner(key, fields, resolutions, properties));
        }

        final String frame = properties.getOutputMode() == DUAL_LINE
                ? this.frameFormatter.formatDualLine(fields, properties)
                : this.frameFormatter.formatSingleLine(fields, properties);

        return List.of(this.singleLineAndDualLineBanner(key, frame, properties.isShowErrors(), resolutions));
    }

    private String errorDiagBanner(final String key,
                                   final Map<String, Object> fields,
                                   final Map<String, ResolutionResult> resolutions,
                                   final FlowWeaverFrameProperties properties) {
        final FrameFormatter.LogFmtFrame frame = this.frameFormatter.formatLogFmtFrame(fields, properties);

        final List<Map.Entry<String, ResolutionResult>> all = resolutions == null
                ? List.of()
                : resolutions.entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getValue() != null)
                .sorted(Map.Entry.comparingByKey())
                .toList();
        final List<Map.Entry<String, ResolutionResult>> errors = all.stream()
                .filter(entry -> entry.getValue().getError() != null)
                .toList();

        final boolean showErrors = properties.isShowErrors();
        final boolean onlyErrors = showErrors && !errors.isEmpty();
        final List<Map.Entry<String, ResolutionResult>> listed = onlyErrors ? errors : all;

        final StringBuilder sb = new StringBuilder();
        sb.append(LF).append(HASH_TAG).append(LF);
        sb.append(" - Flow Weaver Result(").append(key).append(") [")
                .append(frame.fieldCount()).append("]").append(LF);
        sb.append(frame.line()).append(LF);

        if (showErrors || !listed.isEmpty()) {
            sb.append(EN_DASH).append(LF);
        }
        if (showErrors) {
            sb.append(" - Flow Weaver Errors(").append(key).append(") [")
                    .append(errors.size()).append("]").append(LF);
        }

        this.appendErrorDiagGroups(sb, listed, onlyErrors);

        sb.append(HASH_TAG);
        return sb.toString();
    }

    private void appendErrorDiagGroups(final StringBuilder sb,
                                       final List<Map.Entry<String, ResolutionResult>> resolutions,
                                       final boolean withError) {
        int number = 1;
        for (boolean responseGroup : new boolean[]{false, true}) {
            final List<Map.Entry<String, ResolutionResult>> group = resolutions.stream()
                    .filter(entry -> ResolveHelper.isResponseExpression(entry.getValue().getExpression()) == responseGroup)
                    .toList();
            if (group.isEmpty()) {
                continue;
            }

            final String groupName = responseGroup ? OUTPUT_GROUP : INPUT_GROUP;
            final String snapshot = group.stream()
                    .map(Map.Entry::getValue)
                    .map(ResolutionResult::getSnapshot)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);

            sb.append("snapshot(").append(groupName).append("): ")
                    .append(snapshot == null ? "null" : snapshot).append(LF);

            for (Map.Entry<String, ResolutionResult> entry : group) {
                this.appendErrorDiagResolution(sb, number++, entry.getKey(), entry.getValue(), withError);
            }
        }
    }

    private void appendErrorDiagResolution(final StringBuilder sb,
                                           final int number,
                                           final String key,
                                           final ResolutionResult resolution,
                                           final boolean withError) {
        sb.append("\t * [").append(number).append("] key=").append(key);
        if (withError) {
            if (resolution.getValue() == null) {
                sb.append(", fieldState=ABSENT");
            } else {
                sb.append(", fieldValue=").append(resolution.getValue());
            }
        }
        sb.append(LF);

        this.appendErrorDiagProperty(sb, "rootScope", resolution.getRootScope());
        this.appendErrorDiagProperty(sb, "expression", resolution.getExpression());
        this.appendErrorDiagProperty(sb, "suggested", resolution.getSuggested());
        this.appendErrorDiagProperty(sb, "value", resolution.getValue());
        this.appendErrorDiagProperty(sb, "fallback", resolution.isFallback());
        this.appendErrorDiagProperty(sb, "duration", resolution.getDuration());
        this.appendErrorDiagProperty(sb, "resolvedPath", resolution.getResolvedPath());

        if (withError) {
            final ResolutionError error = resolution.getError();
            sb.append("\t\t # - error.message=").append(quote(error.getMessage())).append(LF);
            final List<String> suggestions = error.getSuggestions();
            if (suggestions != null) {
                for (int i = 0; i < suggestions.size(); i++) {
                    sb.append("\t\t # - error.suggestion_").append(i).append("=")
                            .append(quote(suggestions.get(i))).append(LF);
                }
            }
        }
    }

    private void appendErrorDiagProperty(final StringBuilder sb, final String name, final Object value) {
        sb.append("\t\t ").append(name).append('=')
                .append(value == null ? "null" : value).append(LF);
    }

    private static String quote(final String value) {
        if (value == null) {
            return "\"null\"";
        }
        final StringBuilder sb = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            final char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    private String singleLineAndDualLineBanner(final String key,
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
