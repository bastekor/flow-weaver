package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.service;

import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheRequest;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheResult;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.repository.CacheStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.DEFAULT_DESCRIPTION;
import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.DEFAULT_EXCEPTION;
import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.DEFAULT_VALUE;

/** Plantilla técnica reutilizable para operaciones idempotentes. */
@Service("idempotencyCacheTemplate")
public class IdempotencyCacheTemplate {

    @Autowired
    private KeyComputer keyComputer;

    @Autowired
    private CacheLookup lookup;

    @Autowired
    private CacheStore store;

    @BusinessLog(
            group = IdempotencyConstants.GROUP,
            code = IdempotencyConstants.IDEMPOTENT_OPERATION,
            mode = Mode.MERGED,
            description = "request.keyPrefix",
            defaultDescription = DEFAULT_DESCRIPTION,
            value = "response.hit",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public CacheResult getOrCompute(CacheRequest request) {
        String key = keyComputer.compute(request);
        CacheResult cached = lookup.find(key);
        if (cached.isHit()) {
            return cached;
        }
        return store.put(key, request.getPayload());
    }

    @BusinessLog(
            group = IdempotencyConstants.GROUP,
            code = IdempotencyConstants.CACHE_HEALTH,
            value = "response",
            defaultValue = "DOWN"
    )
    public String health() {
        return "UP";
    }
}
