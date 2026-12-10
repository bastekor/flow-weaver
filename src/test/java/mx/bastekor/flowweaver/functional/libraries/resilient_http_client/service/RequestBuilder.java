package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpRequestSpec;
import org.springframework.stereotype.Service;

@Service("httpRequestBuilder")
public class RequestBuilder {

    @AuditTrail(
            businessLogCode = HttpClientConstants.HTTP_CALL,
            code = HttpClientConstants.BUILD_REQUEST,
            description = "args[0].url",
            defaultDescription = "Sin URL",
            value = "response",
            defaultValue = "SIN-REQUEST"
    )
    public String build(HttpRequestSpec spec) {
        return spec.getMethod() + " " + spec.getUrl();
    }
}
