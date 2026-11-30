package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HttpClientConstants {

    public static final String GROUP = "RESILIENT-HTTP";
    public static final String HTTP_CALL = "HTTP-CALL";
    public static final String HTTP_HEALTH = "HTTP-HEALTH";
    public static final String BUILD_REQUEST = "BUILD-REQUEST";
    public static final String EXECUTE_REQUEST = "EXECUTE-REQUEST";
    public static final String PARSE_RESPONSE = "PARSE-RESPONSE";
    public static final String LEGACY_HTTP_CALL = "LEGACY-HTTP-CALL";

    public static final String DEFAULT_DESCRIPTION = "Llamada HTTP resiliente";
    public static final String DEFAULT_VALUE = "SIN-RESULTADO";
    public static final String DEFAULT_EXCEPTION = "Fallo HTTP";
}
