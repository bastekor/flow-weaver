package mx.bastekor.flowweaver.functional.libraries.idempotency_cache;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheRequest;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheResult;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.exception.CacheBackendException;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.service.IdempotencyCacheTemplate;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.service.LegacyKeyComputer;
import mx.bastekor.flowweaver.functional.support.AbstractTraceTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.IDEMPOTENT_OPERATION;
import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.LOOKUP_CACHE;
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
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.group=CACHE-CONFIG",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.code=IDEMPOTENT-OPERATION",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.mode=MERGED",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[0].key=keyPrefix",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[0].value=request.keyPrefix",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[0].default-value=SIN-PREFIJO",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[1].key=payload",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[1].value=request.payload",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[1].default-value=SIN-PAYLOAD",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[2].key=dottedKey",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[2].value=request.metadata[\"campo.conPunto\"]",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[2].default-value=SIN-METADATO",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[3].key=missing",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[3].value=request.noExiste",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[3].default-value=NO-RESUELTO",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[4].key=source",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[4].value=request.keyPrefix",
        "flow-weaver.business-logs.IDEMPOTENT-OPERATION.data-in-out[4].default-value=ORIGEN-DESCONOCIDO",
        "flow-weaver.audit-trails.LOOKUP-CACHE.group=CACHE-CONFIG",
        "flow-weaver.audit-trails.LOOKUP-CACHE.business-log-code=IDEMPOTENT-OPERATION",
        "flow-weaver.audit-trails.LOOKUP-CACHE.code=LOOKUP-CACHE",
        "flow-weaver.audit-trails.LOOKUP-CACHE.mode=DYNAMIC",
        "flow-weaver.audit-trails.LOOKUP-CACHE.description=args[0]",
        "flow-weaver.audit-trails.LOOKUP-CACHE.default-description=Sin clave",
        "flow-weaver.audit-trails.LOOKUP-CACHE.value=response.hit",
        "flow-weaver.audit-trails.LOOKUP-CACHE.default-value=MISS"
})
class IdempotencyCacheTraceTest extends AbstractTraceTest {

    @Autowired
    private IdempotencyCacheTemplate template;

    @Autowired
    private LegacyKeyComputer legacyKeyComputer;

    @Test
    void getOrComputeResolvesExpressionsFallbacksAndMergedConfig() {
        CacheResult result = template.getOrCompute(request("REQ", "payload"));

        awaitResponses(7);

        RequestDTO root = byCode(IDEMPOTENT_OPERATION).getRequestDTO();
        assertEquals(Phase.EXIT, root.getPhase());
        assertEquals("SOURCE_SUCCESS", root.getStatus());
        assertEquals("MERGED", root.getMode());
        assertEquals("CACHE-CONFIG", root.getGroup());
        assertEquals("REQ", root.getDescription());
        assertEquals(String.valueOf(result.isHit()), root.getResult());

        Map<String, String> data = root.getData().getDataInOut();
        assertEquals("REQ", data.get("keyPrefix"));
        assertEquals("payload", data.get("payload"));
        assertEquals("valor-punto", data.get("dottedKey"));
        assertEquals("NO-RESUELTO", data.get("missing"));
        assertEquals("REQ", data.get("source"));

        assertTrue(root.getResolutions().get("data_in_out_missing").isFallback());
        assertNotNull(root.getResolutions().get("data_in_out_missing").getError());
        assertFalse(root.getResolutions().get("data_in_out_keyPrefix").isFallback());
        assertEquals("NO-RESUELTO", byCode(IDEMPOTENT_OPERATION).getFields().get("data_in_out_missing"));
        assertEquals(StatusEnum.INTERNAL_SUCCESS,
                byCode(IDEMPOTENT_OPERATION).getFields().get(PROCESS_STATUS));

        List<FlowWeaverResponse> lookups = byCodeAll(LOOKUP_CACHE);
        assertEquals(2, lookups.size());
        FlowWeaverResponse lookupExit = lookups.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .findFirst().orElseThrow();
        assertEquals("DYNAMIC", lookupExit.getRequestDTO().getMode());
        assertEquals("REQ-7", lookupExit.getRequestDTO().getDescription());

        assertAsyncThreads();
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void legacyKeyWithoutDynamicConfigUsesTheLibraryErrorIdentity() {
        assertEquals("req", legacyKeyComputer.legacyKey("REQ"));

        awaitResponses(2);

        FlowWeaverResponse error = responses.stream()
                .filter(rs -> "C_ERR#".equals(rs.getRequestDTO().getCode()))
                .findFirst().orElseThrow();
        assertEquals("ID_ERR#", error.getRequestDTO().getId());
        assertEquals("GC_ERR#", error.getRequestDTO().getGroup());
        assertEquals(StatusEnum.INTERNAL_ERROR, error.getFields().get(PROCESS_STATUS));
    }

    @Test
    void backendFailureResolvesExceptionMessageAndFlagsTheSnapshot() {
        CacheBackendException thrown = assertThrows(CacheBackendException.class,
                () -> template.getOrCompute(request("backend-down", "payload")));

        awaitResponses(5);

        FlowWeaverResponse failed = byCode(IDEMPOTENT_OPERATION);
        assertEquals(Phase.EXIT, failed.getRequestDTO().getPhase());
        assertEquals("SOURCE_FAILURE", failed.getRequestDTO().getStatus());
        assertEquals(thrown.getMessage(), failed.getRequestDTO().getResult());
        assertTrue(failed.getMethodSnapshotDTO().isException());
        assertEquals("getOrCompute", failed.getMethodSnapshotDTO().getMethodName());
    }

    private static CacheRequest request(String prefix, String payload) {
        return new CacheRequest(prefix, payload, Map.of("campo.conPunto", "valor-punto"));
    }
}
