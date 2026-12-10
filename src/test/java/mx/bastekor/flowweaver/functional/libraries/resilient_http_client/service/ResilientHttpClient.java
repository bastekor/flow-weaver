package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service;

import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpRequestSpec;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.DEFAULT_DESCRIPTION;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.DEFAULT_EXCEPTION;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.DEFAULT_VALUE;

/** Componente técnico reutilizable: consumido por cualquier servicio del proyecto. */
@Service("resilientHttpClient")
public class ResilientHttpClient {

    @Autowired
    private RequestBuilder builder;

    @Autowired
    private RemoteExecutor executor;

    @Autowired
    private ResponseParser parser;

    @BusinessLog(
            group = HttpClientConstants.GROUP,
            code = HttpClientConstants.HTTP_CALL,
            mode = Mode.MERGED,
            description = "spec.url",
            defaultDescription = DEFAULT_DESCRIPTION,
            value = "response.status",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public HttpResult call(HttpRequestSpec spec) {
        String built = builder.build(spec);
        String raw = executor.execute(built);
        return parser.parse(raw);
    }

    @BusinessLog(
            group = HttpClientConstants.GROUP,
            code = HttpClientConstants.HTTP_HEALTH,
            value = "response",
            defaultValue = "DOWN"
    )
    public String health() {
        return "UP";
    }
}
