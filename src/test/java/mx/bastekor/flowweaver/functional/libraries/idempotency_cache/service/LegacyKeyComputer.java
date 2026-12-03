package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants;
import org.springframework.stereotype.Service;

@Service("legacyIdempotencyKeyComputer")
public class LegacyKeyComputer {

    /** DYNAMIC sin entrada en la configuración: fuerza el DTO por default de la librería. */
    @AuditTrail(
            businessLogCode = IdempotencyConstants.IDEMPOTENT_OPERATION,
            code = IdempotencyConstants.LEGACY_KEY,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public String legacyKey(String prefix) {
        return prefix.toLowerCase();
    }
}
