package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class IdempotencyConstants {

    public static final String GROUP = "IDEMPOTENCY-CACHE";
    public static final String IDEMPOTENT_OPERATION = "IDEMPOTENT-OPERATION";
    public static final String CACHE_HEALTH = "CACHE-HEALTH";
    public static final String COMPUTE_KEY = "COMPUTE-KEY";
    public static final String LOOKUP_CACHE = "LOOKUP-CACHE";
    public static final String STORE_CACHE = "STORE-CACHE";
    public static final String LEGACY_KEY = "LEGACY-KEY";

    public static final String DEFAULT_DESCRIPTION = "Operación idempotente";
    public static final String DEFAULT_VALUE = "SIN-RESULTADO";
    public static final String DEFAULT_EXCEPTION = "Fallo de idempotencia";
}
