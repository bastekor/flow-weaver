package mx.bastekor.flowweaver.config.properties;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades de comportamiento de flow-weaver (profundidad de anidamiento,
 * intentos de entrega del resultado y traza por default ante fallos sin
 * recuperación). Se enlaza desde {@code flow-weaver.behavior.*}.
 */
@Setter
@Getter
@Slf4j
@ConfigurationProperties(prefix = "flow-weaver.behavior")
public class FlowWeaverBehaviorProperties {

    private static final String PROPERTY_NAME = "flow-weaver.behavior.max-attempts";
    public static final String MSG_DEFAULT_VALUE = " Valor asignado por default de reintentos = '{}'";
    public static final String MSG_001 = PROPERTY_NAME + "={} no es un valor válido (debe ser >= {}). " + MSG_DEFAULT_VALUE;
    public static final String MSG_002 = PROPERTY_NAME + "={} excede el máximo permitido ({}). " +  MSG_DEFAULT_VALUE;

    public static final int MAX_ATTEMPTS_LIMIT = 10;
    private static final int MIN_ATTEMPTS = 1;

    private int maxDepth = 3;
    private int maxAttempts = 3;
    private boolean printFallback = true;

    @PostConstruct
    void validate() {
        if (maxAttempts < MIN_ATTEMPTS) {
            log.warn(MSG_001, maxAttempts, MIN_ATTEMPTS, MIN_ATTEMPTS);
            maxAttempts = MIN_ATTEMPTS;
        } else if (maxAttempts > MAX_ATTEMPTS_LIMIT) {
            log.warn(MSG_002, maxAttempts, MAX_ATTEMPTS_LIMIT, MAX_ATTEMPTS_LIMIT);
            maxAttempts = MAX_ATTEMPTS_LIMIT;
        }
    }
}