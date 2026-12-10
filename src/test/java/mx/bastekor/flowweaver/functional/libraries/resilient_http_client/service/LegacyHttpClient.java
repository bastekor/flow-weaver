package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants;
import org.springframework.stereotype.Service;

@Service("legacyHttpClient")
public class LegacyHttpClient {

    /** DYNAMIC sin entrada en la configuración: fuerza el DTO por default de la librería. */
    @AuditTrail(
            businessLogCode = HttpClientConstants.HTTP_CALL,
            code = HttpClientConstants.LEGACY_HTTP_CALL,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public String legacyCall(String url) {
        return url.toLowerCase();
    }
}
