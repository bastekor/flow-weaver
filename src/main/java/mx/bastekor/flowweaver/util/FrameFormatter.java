package mx.bastekor.flowweaver.util;

import lombok.extern.slf4j.Slf4j;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static org.apache.commons.lang3.StringUtils.EMPTY;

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
