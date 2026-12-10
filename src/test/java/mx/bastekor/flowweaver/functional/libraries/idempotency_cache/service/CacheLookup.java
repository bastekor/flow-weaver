package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheResult;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.exception.CacheBackendException;
import org.springframework.stereotype.Service;

@Service("idempotencyCacheLookup")
public class CacheLookup {

    @AuditTrail(
            businessLogCode = IdempotencyConstants.IDEMPOTENT_OPERATION,
            code = IdempotencyConstants.LOOKUP_CACHE,
            mode = Mode.DYNAMIC,
            defaultValue = "MISS",
            exception = "exception.message",
            defaultException = "Backend caído"
    )
    public CacheResult find(String key) {
        if (key.contains("backend-down")) {
            throw new CacheBackendException("Backend de caché no disponible");
        }
        if (key.contains("cached")) {
            return new CacheResult(true, "VALOR-" + key, 1);
        }
        return new CacheResult(false, "", 0);
    }
}
