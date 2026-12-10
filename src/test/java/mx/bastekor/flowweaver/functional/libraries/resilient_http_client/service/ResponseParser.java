package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpResult;
import org.springframework.stereotype.Service;

@Service("httpResponseParser")
public class ResponseParser {

    @AuditTrail(
            businessLogCode = HttpClientConstants.HTTP_CALL,
            code = HttpClientConstants.PARSE_RESPONSE,
            value = "response.status",
            defaultValue = "0"
    )
    public HttpResult parse(String raw) {
        return new HttpResult(200, raw, 1L);
    }
}
