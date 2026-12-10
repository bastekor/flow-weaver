package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.exception.RemoteCallException;
import org.springframework.stereotype.Service;

@Service("httpRemoteExecutor")
public class RemoteExecutor {

    @AuditTrail(
            businessLogCode = HttpClientConstants.HTTP_CALL,
            code = HttpClientConstants.EXECUTE_REQUEST,
            mode = Mode.DYNAMIC,
            defaultValue = "0",
            exception = "exception.message",
            defaultException = "Remoto no disponible"
    )
    public String execute(String builtRequest) {
        if (builtRequest.contains("/fail")) {
            throw new RemoteCallException("Servidor remoto caído");
        }
        return "RAW-OK";
    }
}
