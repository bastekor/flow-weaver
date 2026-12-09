package mx.bastekor.flowweaver.util;

import mx.bastekor.flowweaver.resolver.ResolutionResult;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Agrupa las resoluciones de una petición en entrada ({@code jsonReq}) y
 * salida ({@code jsonRes}), y separa las que fallaron. Es la fuente común
 * para {@code ERROR_DIAG} y {@code JSON_LINE}.
 */
final class ResolutionGroups {

    static final String JSON_REQ = "jsonReq";
    static final String JSON_RES = "jsonRes";

    record Entry(String key, ResolutionResult result) {
    }

    private final List<Entry> all;
    private final List<Entry> errors;

    private ResolutionGroups(List<Entry> all, List<Entry> errors) {
        this.all = all;
        this.errors = errors;
    }

    static ResolutionGroups from(Map<String, ResolutionResult> resolutions) {
        final List<Entry> all = resolutions == null
                ? List.of()
                : resolutions.entrySet().stream()
                .filter(entry -> entry.getKey() != null && entry.getValue() != null)
                .map(entry -> new Entry(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(Entry::key))
                .toList();
        final List<Entry> errors = all.stream()
                .filter(entry -> entry.result().getError() != null)
                .toList();
        return new ResolutionGroups(all, errors);
    }

    static boolean isResponse(Entry entry) {
        return isResponse(entry.result());
    }

    static boolean isResponse(ResolutionResult result) {
        return ResolveHelper.isResponseExpression(result.getExpression());
    }

    static String snapshot(List<Entry> entries) {
        return entries.stream()
                .map(Entry::result)
                .map(ResolutionResult::getSnapshot)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    List<Entry> all() {
        return this.all;
    }

    List<Entry> errors() {
        return this.errors;
    }
}
