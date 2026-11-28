package mx.bastekor.flowweaver.util;

import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static org.apache.commons.lang3.StringUtils.EMPTY;
import static org.springframework.util.CollectionUtils.isEmpty;

@Slf4j
@Component
public class FrameFormatter {

    public String format(Map<String, Object> fields, FlowWeaverFrameProperties properties) {
        List<Map.Entry<String, Object>> entries = new ArrayList<>(fields.entrySet());

        entries = this.filterExcluded(entries, properties);
        entries = this.filterNullsAndBlanks(entries, properties);

        if (properties.getOutputMode() == DUAL_LINE) {
            return this.formatDualLine(entries, properties);
        }
        return this.formatSingleLine(entries, properties);
    }

    private List<Map.Entry<String, Object>> filterExcluded(
            List<Map.Entry<String, Object>> entries, FlowWeaverFrameProperties properties) {
        if (isEmpty(properties.getExcludedKeys())) {
            return entries;
        }

        final Set<String> frameKeys = entries.stream()
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());

        final Set<String> excludedKeys = new HashSet<>(properties.getExcludedKeys());
        final Set<String> existing = new HashSet<>(excludedKeys);
        existing.retainAll(frameKeys);
        final Set<String> missing = new HashSet<>(excludedKeys);
        missing.removeAll(frameKeys);

        final String msgMissing = "flow-weaver.frame.excluded-keys contiene '{}' que no apareció en el frame; verifica el nombre de la clave o si el campo es condicional.";
        missing.forEach(key -> log.warn(msgMissing, key));


        return entries.stream()
                .filter(e -> !existing.contains(e.getKey()))
                .toList();
    }

    private List<Map.Entry<String, Object>> filterNullsAndBlanks(
            List<Map.Entry<String, Object>> entries, FlowWeaverFrameProperties properties) {
        return entries.stream()
                .filter(e -> {
                    if (properties.isSkipNulls() && e.getValue() == null) return false;
                    if (properties.isSkipBlanks()) {
                        String str = e.getValue() != null ? e.getValue().toString() : EMPTY;
                        return !str.trim().isEmpty();
                    }
                    return true;
                })
                .toList();
    }

    private String formatSingleLine(List<Map.Entry<String, Object>> entries, FlowWeaverFrameProperties properties) {
        // Revisar el escenario en donde sean el mismo valor y revisar la excepción a retornar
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

    private String formatDualLine(List<Map.Entry<String, Object>> entries, FlowWeaverFrameProperties properties) {
        String keys = entries.stream()
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(properties.getEntrySeparator()));
        String values = entries.stream()
                .map(e -> this.valueToString(e.getValue()))
                .collect(Collectors.joining(properties.getEntrySeparator()));
        return keys + "\n" + values;
    }

    private String valueToString(Object value) {
        if (value == null) return EMPTY;
        return String.valueOf(value);
    }
}
