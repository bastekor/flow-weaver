package mx.bastekor.flowweaver.functional.libraries.resilient_http_client;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpRequestSpec;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpResult;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.exception.RemoteCallException;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service.LegacyHttpClient;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service.ResilientHttpClient;
import mx.bastekor.flowweaver.functional.support.AbstractTraceTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.EXECUTE_REQUEST;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.HTTP_CALL;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=6",
        "flow-weaver.frame.show-errors=true",
        "flow-weaver.business-logs.HTTP-CALL.group=HTTP-CONFIG",
        "flow-weaver.business-logs.HTTP-CALL.code=HTTP-CALL",
        "flow-weaver.business-logs.HTTP-CALL.mode=MERGED",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[0].key=url",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[0].value=spec.url",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[0].default-value=SIN-URL",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[1].key=method",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[1].value=spec.method",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[1].default-value=GET",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[2].key=dottedKey",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[2].value=spec.headers[\"campo.conPunto\"]",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[2].default-value=SIN-HEADER",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[3].key=missing",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[3].value=spec.noExiste",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[3].default-value=NO-RESUELTO",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[4].key=source",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[4].value=spec.method",
        "flow-weaver.business-logs.HTTP-CALL.data-in-out[4].default-value=ORIGEN-DESCONOCIDO",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.group=HTTP-CONFIG",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.business-log-code=HTTP-CALL",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.code=EXECUTE-REQUEST",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.mode=DYNAMIC",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.description=args[0]",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.default-description=Sin petición",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.value=response",
        "flow-weaver.audit-trails.EXECUTE-REQUEST.default-value=0"
})
class ResilientHttpClientTraceTest extends AbstractTraceTest {

    @Autowired
    private ResilientHttpClient client;

    @Autowired
    private LegacyHttpClient legacyClient;

    @Test
    void callResolvesExpressionsFallbacksAndMergedConfig() {
        HttpResult result = client.call(spec("/api/resource"));

        awaitResponses(7);

        RequestDTO root = byCode(HTTP_CALL).getRequestDTO();
        assertEquals(Phase.EXIT, root.getPhase());
        assertEquals("SOURCE_SUCCESS", root.getStatus());
        assertEquals("MERGED", root.getMode());
        assertEquals("HTTP-CONFIG", root.getGroup());
        assertEquals("https://api.test/api/resource", root.getDescription());
        assertEquals(String.valueOf(result.getStatus()), root.getResult());

        Map<String, String> data = root.getData().getDataInOut();
        assertEquals("https://api.test/api/resource", data.get("url"));
        assertEquals("GET", data.get("method"));
        assertEquals("valor-punto", data.get("dottedKey"));
        assertEquals("NO-RESUELTO", data.get("missing"));
        assertEquals("GET", data.get("source"));

        assertTrue(root.getResolutions().get("data_in_out_missing").isFallback());
        assertNotNull(root.getResolutions().get("data_in_out_missing").getError());
        assertFalse(root.getResolutions().get("data_in_out_url").isFallback());
        assertEquals("NO-RESUELTO", byCode(HTTP_CALL).getFields().get("data_in_out_missing"));
        assertEquals(StatusEnum.INTERNAL_SUCCESS, byCode(HTTP_CALL).getFields().get(PROCESS_STATUS));

        List<FlowWeaverResponse> executions = byCodeAll(EXECUTE_REQUEST);
        assertEquals(2, executions.size());
        FlowWeaverResponse executionExit = executions.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .findFirst().orElseThrow();
        assertEquals("DYNAMIC", executionExit.getRequestDTO().getMode());
        assertEquals("GET https://api.test/api/resource", executionExit.getRequestDTO().getDescription());
        assertEquals("RAW-OK", executionExit.getRequestDTO().getResult());

        assertAsyncThreads();
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void legacyCallWithoutDynamicConfigUsesTheLibraryErrorIdentity() {
        assertEquals("https://api.test/api", legacyClient.legacyCall("https://api.test/API"));

        awaitResponses(2);

        FlowWeaverResponse error = responses.stream()
                .filter(rs -> "C_ERR#".equals(rs.getRequestDTO().getCode()))
                .findFirst().orElseThrow();
        assertEquals("ID_ERR#", error.getRequestDTO().getId());
        assertEquals("GC_ERR#", error.getRequestDTO().getGroup());
        assertEquals(StatusEnum.INTERNAL_ERROR, error.getFields().get(PROCESS_STATUS));
    }

    @Test
    void remoteFailureResolvesExceptionMessageAndFlagsTheSnapshot() {
        RemoteCallException thrown = assertThrows(RemoteCallException.class,
                () -> client.call(spec("/fail")));

        awaitResponses(5);

        FlowWeaverResponse failed = byCode(HTTP_CALL);
        assertEquals(Phase.EXIT, failed.getRequestDTO().getPhase());
        assertEquals("SOURCE_FAILURE", failed.getRequestDTO().getStatus());
        assertEquals(thrown.getMessage(), failed.getRequestDTO().getResult());
        assertTrue(failed.getMethodSnapshotDTO().isException());
        assertEquals("call", failed.getMethodSnapshotDTO().getMethodName());
    }

    private static HttpRequestSpec spec(String path) {
        return new HttpRequestSpec("https://api.test" + path, "GET",
                Map.of("campo.conPunto", "valor-punto"));
    }
}
