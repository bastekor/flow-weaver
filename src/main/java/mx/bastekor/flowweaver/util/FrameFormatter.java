package mx.bastekor.flowweaver.util;

import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static org.apache.commons.lang3.StringUtils.LF;
import static org.springframework.util.CollectionUtils.isEmpty;

@Slf4j
@Component
public class FrameFormatter {

    private static final String RESULT_MSG = "msg=\"flow-weaver result\"";
    private static final String ERROR_MSG = "msg=\"flow-weaver error\"";

    /**
     * Línea logfmt de resultado junto con la cantidad de campos que
     * realmente se renderizaron después de aplicar los filtros del frame.
     */
    public record LogFmtFrame(String line, int fieldCount) {
    }

    public String format(Map<String, Object> fields, FlowWeaverFrameProperties properties) {
        return switch (properties.getOutputMode()) {
            case DUAL_LINE -> this.formatDualLine(fields, properties);
            case SINGLE_LINE -> this.formatSingleLine(fields, properties);
            case LOG_FMT, ERROR_DIAG -> String.join(LF, this.formatLogFmt(fields, null, properties));
        };
    }

    public String formatSingleLine(Map<String, Object> fields, FlowWeaverFrameProperties properties) {
        List<Map.Entry<String, Object>> entries = this.prepareEntries(fields, properties);

        if (properties.getEntrySeparator().equals(properties.getPairSeparator())) {
            throw new FlowWeaverException(
                    "entrySeparator ('" + properties.getEntrySeparator()
                            + "') and pairSeparator ('" + properties.getPairSeparator()
                            + "') must differ",
                    INTERNAL_ERROR, true);
        }
        return entries.stream()
                .map(e -> e.getKey() + properties.getPairSeparator() + this.valueToString(e.getValue()))
                .collect(Collectors.joining(properties.getEntrySeparator()));
    }

    public String formatDualLine(Map<String, Object> fields, FlowWeaverFrameProperties properties) {
        List<Map.Entry<String, Object>> entries = this.prepareEntries(fields, properties);

        String keys = entries.stream()
                .map(e -> String.valueOf(e.getKey()))
                .collect(Collectors.joining(properties.getEntrySeparator()));
        String values = entries.stream()
                .map(e -> this.valueToString(e.getValue()))
                .collect(Collectors.joining(properties.getEntrySeparator()));
        return keys + LF + values;
    }

    public List<String> formatLogFmt(Map<String, Object> fields,
                                     Map<String, ResolutionResult> resolutions,
                                     FlowWeaverFrameProperties properties) {
        LogFmtFrame frame = this.formatLogFmtFrame(fields, properties);
        List<String> lines = new ArrayList<>();
        lines.add(frame.line());

        if (properties.isShowErrors() && !isEmpty(resolutions)) {
            resolutions.forEach((key, value) -> {
                if (value == null || value.getError() == null) return;

                final ResolutionError error = value.getError();
                StringBuilder line = new StringBuilder(ERROR_MSG);
                this.appendField(line, key, "key");
                this.appendField(line, error.getMessage(), "message");

                List<String> suggestions = error.getSuggestions();
                if (suggestions != null) {
                    for (int i = 0; i < suggestions.size(); i++) {
                        this.appendField(line, suggestions.get(i), "suggestion_" + i);
                    }
                }
                lines.add(line.toString());
            });
        }
        return lines;
    }

    /**
     * Construye la línea logfmt de resultado aplicando los filtros del frame
     * una sola vez. Devuelve también la cantidad de campos renderizados para
     * que otros modos puedan encabezar su salida sin repetir el filtrado.
     */
    public LogFmtFrame formatLogFmtFrame(Map<String, Object> fields,
                                         FlowWeaverFrameProperties properties) {
        List<Map.Entry<String, Object>> entries = this.prepareEntries(fields, properties);
        StringBuilder result = new StringBuilder(RESULT_MSG);
        this.appendPairs(result, entries);
        return new LogFmtFrame(result.toString(), entries.size());
    }

    private void appendPairs(StringBuilder sb, List<Map.Entry<String, Object>> entries) {
        entries.forEach(entry -> this.appendField(sb, entry.getValue(), entry.getKey()));
    }

    private void appendField(StringBuilder sb, Object value, Object key) {
        sb.append(' ').append(this.formatToken(key)).append('=').append(this.formatToken(value));
    }

    /**
     * Representa llaves y valores en logfmt. {@code null}, vacío y solo
     * espacios se dejan explícitos y entre comillas para poder distinguirlos.
     */
    private String formatToken(Object value) {
        if (value == null) return "\"null\"";

        String text = String.valueOf(value);
        if (text.isEmpty()) return "\"\"";
        if (text.isBlank()) return this.quote(text);
        if (this.needsQuoting(text)) return this.quote(text);
        return text;
    }

    private boolean needsQuoting(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c) || c == '"' || c == '\\' || c == '=') return true;
        }
        return false;
    }

    private String quote(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 2).append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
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

    private List<Map.Entry<String, Object>> prepareEntries(Map<String, Object> fields, FlowWeaverFrameProperties properties) {

        List<Map.Entry<String, Object>> entries = fields == null
                ? new ArrayList<>()
                : new ArrayList<>(fields.entrySet());

        entries = this.filterExcluded(entries, properties);
        entries = this.filterNullsAndBlanks(entries, properties);
        return entries;
    }

    private List<Map.Entry<String, Object>> filterExcluded(
            List<Map.Entry<String, Object>> entries, FlowWeaverFrameProperties properties) {

        record ConfiguredKey(String property, String original) {
        }

        final Map<String, ConfiguredKey> configured = new HashMap<>();
        properties.getExcludedKeys()
                .forEach(key -> configured.putIfAbsent(key, new ConfiguredKey("excluded-keys", key)));
        properties.getExcludeDataInKeys()
                .forEach(key -> configured.putIfAbsent("data_in_" + key,
                        new ConfiguredKey("exclude-data-in-keys", key)));
        properties.getExcludeDataOutKeys()
                .forEach(key -> configured.putIfAbsent("data_out_" + key,
                        new ConfiguredKey("exclude-data-out-keys", key)));
        properties.getExcludeDataInOutKeys()
                .forEach(key -> configured.putIfAbsent("data_in_out_" + key,
                        new ConfiguredKey("exclude-data-in-out-keys", key)));

        if (configured.isEmpty()) {
            return entries;
        }

        final Set<String> frameKeys = entries.stream()
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());

        final Set<String> missing = new HashSet<>(configured.keySet());
        missing.removeAll(frameKeys);

        final String msgMissing = "flow-weaver.frame.excluded-keys contiene '{}' que no apareció en el frame; verifica el nombre de la clave o si el campo es condicional.";
        final String msgScopedMissing = "flow-weaver.frame.{} contiene '{}' (key final '{}') que no apareció en el frame; verifica el nombre de la clave o si el campo es condicional.";
        missing.forEach(key -> {
            final ConfiguredKey configuredKey = configured.get(key);
            if ("excluded-keys".equals(configuredKey.property())) {
                log.warn(msgMissing, key);
            } else {
                log.warn(msgScopedMissing, configuredKey.property(), configuredKey.original(), key);
            }
        });

        return entries.stream()
                .filter(e -> !configured.containsKey(e.getKey()))
                .toList();
    }

    private List<Map.Entry<String, Object>> filterNullsAndBlanks(
            List<Map.Entry<String, Object>> entries, FlowWeaverFrameProperties properties) {
        return entries.stream()
                .filter(e -> {
                    final Object value = e.getValue();

                    if (properties.isSkipNullsAndBlanks()) {
                        return value != null && !value.toString().trim().isEmpty();
                    }
                    if (properties.isSkipNulls() && value == null) {
                        return false;
                    }
                    if (properties.isSkipBlanks()) {
                        return value == null || !value.toString().trim().isEmpty();
                    }
                    return true;
                })
                .toList();
    }

    private String valueToString(Object value) {
        if (value == null) return null;
        return String.valueOf(value);
    }
}
