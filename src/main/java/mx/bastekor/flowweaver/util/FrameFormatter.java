package mx.bastekor.flowweaver.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
    private static final ObjectMapper JSON_LINE_MAPPER = new ObjectMapper().findAndRegisterModules();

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
            case JSON_LINE -> this.formatJsonLine(null, fields, null, properties);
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

    /**
     * Genera una sola línea JSON compacta con los fields filtrados y el
     * diagnóstico de resoluciones. No usa separadores del frame ni banner.
     */
    public String formatJsonLine(String key,
                                 Map<String, Object> fields,
                                 Map<String, ResolutionResult> resolutions,
                                 FlowWeaverFrameProperties properties) {
        final List<Map.Entry<String, Object>> entries = this.prepareEntries(fields, properties);
        final Map<String, Object> root = new LinkedHashMap<>();
        root.put("msg", "flow-weaver result");
        root.put("key", key);
        root.put("fieldCount", entries.size());
        root.put("fields", this.toFieldsMap(entries));

        if (properties.isShowErrors()) {
            final ResolutionGroups groups = ResolutionGroups.from(resolutions);
            final boolean onlyErrors = !groups.errors().isEmpty();
            final List<ResolutionGroups.Entry> listed = onlyErrors ? groups.errors() : groups.all();
            root.put("errorCount", groups.errors().size());
            root.put("errors", this.buildErrors(listed, onlyErrors));
        }

        try {
            return JSON_LINE_MAPPER.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new FlowWeaverException("Failed to serialize JSON_LINE output: " + e.getMessage(),
                    INTERNAL_ERROR, false);
        }
    }

    private Map<String, Object> toFieldsMap(List<Map.Entry<String, Object>> entries) {
        final Map<String, Object> map = new LinkedHashMap<>();
        entries.forEach(entry -> map.put(entry.getKey(), entry.getValue()));
        return map;
    }

    private Map<String, Object> buildErrors(List<ResolutionGroups.Entry> listed, boolean withError) {
        final Map<String, Object> errors = new LinkedHashMap<>();
        int number = 1;
        number = this.appendJsonGroup(errors, ResolutionGroups.JSON_REQ,
                listed.stream().filter(entry -> !ResolutionGroups.isResponse(entry)).toList(), withError, number);
        this.appendJsonGroup(errors, ResolutionGroups.JSON_RES,
                listed.stream().filter(ResolutionGroups::isResponse).toList(), withError, number);
        return errors;
    }

    private int appendJsonGroup(Map<String, Object> errors,
                                String groupName,
                                List<ResolutionGroups.Entry> groupListed,
                                boolean withError,
                                int number) {
        if (groupListed.isEmpty()) {
            return number;
        }

        final Map<String, Object> group = new LinkedHashMap<>();
        group.put("snapshot", ResolutionGroups.snapshot(groupListed));

        final List<Map<String, Object>> resolutionItems = new ArrayList<>();
        for (ResolutionGroups.Entry entry : groupListed) {
            resolutionItems.add(this.buildResolutionItem(number++, entry, withError));
        }
        group.put("resolutions", resolutionItems);
        errors.put(groupName, group);
        return number;
    }

    private Map<String, Object> buildResolutionItem(int number,
                                                    ResolutionGroups.Entry entry,
                                                    boolean withError) {
        final ResolutionResult resolution = entry.result();
        final Map<String, Object> item = new LinkedHashMap<>();
        item.put("n", number);
        item.put("key", entry.key());
        item.put("rootScope", resolution.getRootScope());
        item.put("expression", resolution.getExpression());
        item.put("suggested", resolution.getSuggested());
        item.put("value", resolution.getValue());
        item.put("fallback", resolution.isFallback());
        item.put("duration", resolution.getDuration());
        item.put("resolvedPath", resolution.getResolvedPath());
        if (withError) {
            final ResolutionError error = resolution.getError();
            final Map<String, Object> errorNode = new LinkedHashMap<>();
            errorNode.put("message", error == null ? null : error.getMessage());
            errorNode.put("suggestions", error == null || error.getSuggestions() == null
                    ? List.of()
                    : error.getSuggestions());
            item.put("error", errorNode);
        }
        return item;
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
