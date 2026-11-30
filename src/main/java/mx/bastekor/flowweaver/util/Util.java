package mx.bastekor.flowweaver.util;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import lombok.NoArgsConstructor;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;

import static org.apache.commons.lang3.StringUtils.LF;
import static org.springframework.util.CollectionUtils.isEmpty;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class Util {

    public static String getDuration(final Instant start, final Instant end) {
        Duration duration = Duration.between(start, end);
        long totalMillis = Math.abs(duration.toMillis());
        String sign = duration.isNegative() ? "-" : "";

        long hours = totalMillis / 3_600_000;
        long minutes = (totalMillis % 3_600_000) / 60_000;
        long seconds = (totalMillis % 60_000) / 1_000;
        long millis = totalMillis % 1_000;

        if (hours > 0) {
            return sign + String.format("%dh %dm %ds %dms", hours, minutes, seconds, millis);
        }
        if (minutes > 0) {
            return sign + String.format("%dm %ds %dms", minutes, seconds, millis);
        }
        if (seconds > 0) {
            return sign + String.format("%ds %dms", seconds, millis);
        }
        return sign + millis + "ms";
    }

    /**
     * Esté método normaliza la entrada de datos transformandolo a modo de nuestro uso. ejemplos en los pasos
     * </br>
     * 1. arg[0] → args0, args[1] → args1, arg_2 → args2, args-3 → args3</br>
     * 2. arg0 → args0, ARGS1 → args1</br>
     * 3. Arg0 → args0</br>
     * @param expression Expresión de entrada a resolver
     * @return Valor normalizado
     */
    public static String normalizeInput(final String expression) {
        int dotIdx = expression.indexOf('.');
        String first = (dotIdx >= 0) ? expression.substring(0, dotIdx) : expression;
        String rest = (dotIdx >= 0) ? expression.substring(dotIdx) : "";

        return first.replaceAll("[\\[\\]_\\-]", "")
                .replaceFirst("(?i)^args?", "args")
                + rest;
    }

    public static String printFormatOfTheResult(final String key,
                                                final String frame,
                                                boolean isShowErrors,
                                                final Map<String, ResolutionResult> resolutions) {
        final String hashTag = "#".repeat(50);
        final String enDash = "-".repeat(50);

        /*
         - Flow Weaver Result(key[uuid|groupCode|code])...
        ##################################################
        << - DUAL_LINE - >>
        keyA|keyB|keyC
        valueA|valueB|valueC

        << - SINGLE_LINE - >> Ej.[entry-separator="|", pair-separator="="]
        keyA=valueA|keyB=valueB|keyC=valueC
        --------------------------------------------------
         - Flow Weaver Errors(uuid|groupCode|code)...
            * key=keyA, message=messageB
                - suggestion=suggestion1
                - suggestion=suggestionN
        ##################################################
         */

        StringBuilder sb = new StringBuilder();
        sb.append(LF).append(hashTag).append(LF);
        sb.append(" - Flow Weaver Result").append("(").append(key).append(")").append(LF);
        sb.append(frame).append(LF);
        if (isShowErrors && !isEmpty(resolutions)) {
            sb.append(enDash).append(LF);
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
        sb.append(hashTag);
        return sb.toString();
    }
}