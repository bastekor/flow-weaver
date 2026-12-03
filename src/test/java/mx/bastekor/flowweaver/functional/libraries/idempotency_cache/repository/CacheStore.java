package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.repository;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheResult;
import org.springframework.stereotype.Component;

@Component("idempotencyCacheStore")
public class CacheStore {

    @AuditTrail(
            businessLogCode = IdempotencyConstants.IDEMPOTENT_OPERATION,
            code = IdempotencyConstants.STORE_CACHE,
            value = "response.hit",
            defaultValue = "false"
    )
    public CacheResult put(String key, String payload) {
        return new CacheResult(true, payload, 1);
    }
}
