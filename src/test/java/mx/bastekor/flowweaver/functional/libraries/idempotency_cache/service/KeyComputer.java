package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheRequest;
import org.springframework.stereotype.Service;

@Service("idempotencyKeyComputer")
public class KeyComputer {

    @AuditTrail(
            businessLogCode = IdempotencyConstants.IDEMPOTENT_OPERATION,
            code = IdempotencyConstants.COMPUTE_KEY,
            description = "args[0].keyPrefix",
            defaultDescription = "Sin prefijo",
            value = "response",
            defaultValue = "SIN-KEY"
    )
    public String compute(CacheRequest request) {
        return request.getKeyPrefix() + "-" + request.getPayload().length();
    }
}
