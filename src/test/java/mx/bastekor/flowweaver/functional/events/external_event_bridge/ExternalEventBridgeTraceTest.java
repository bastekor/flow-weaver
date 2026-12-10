package mx.bastekor.flowweaver.functional.events.external_event_bridge;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.IncomingEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.NormalizedEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.exception.UnmappableEventException;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.service.ExternalEventBridge;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.service.LegacyBridgeMapper;
import mx.bastekor.flowweaver.functional.support.AbstractTraceTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.BRIDGE_EXTERNAL_EVENT;
import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.NORMALIZE_EVENT;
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
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.group=BRIDGE-CONFIG",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.code=BRIDGE-EXTERNAL-EVENT",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.mode=MERGED",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[0].key=eventId",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[0].value=event.eventId",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[0].default-value=SIN-ID",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[1].key=source",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[1].value=event.source",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[1].default-value=SIN-FUENTE",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[2].key=dottedKey",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[2].value=event.metadata[\"campo.conPunto\"]",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[2].default-value=SIN-METADATO",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[3].key=missing",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[3].value=event.noExiste",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[3].default-value=NO-RESUELTO",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[4].key=origin",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[4].value=event.source",
        "flow-weaver.business-logs.BRIDGE-EXTERNAL-EVENT.data-in-out[4].default-value=ORIGEN-DESCONOCIDO",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.group=BRIDGE-CONFIG",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.business-log-code=BRIDGE-EXTERNAL-EVENT",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.code=NORMALIZE-EVENT",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.mode=DYNAMIC",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.description=args[0].eventId",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.default-description=Evento sin id",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.value=response.eventId",
        "flow-weaver.audit-trails.NORMALIZE-EVENT.default-value=SIN-ID"
})
class ExternalEventBridgeTraceTest extends AbstractTraceTest {

    @Autowired
    private ExternalEventBridge bridge;

    @Autowired
    private LegacyBridgeMapper mapper;

    @Test
    void bridgeResolvesExpressionsFallbacksAndMergedConfig() {
        NormalizedEvent response = bridge.bridge(event("EVT-1"));

        awaitResponses(7);

        RequestDTO root = byCode(BRIDGE_EXTERNAL_EVENT).getRequestDTO();
        assertEquals(Phase.EXIT, root.getPhase());
        assertEquals("SOURCE_SUCCESS", root.getStatus());
        assertEquals("MERGED", root.getMode());
        assertEquals("BRIDGE-CONFIG", root.getGroup());
        assertEquals("KAFKA", root.getDescription());
        assertEquals("BASE,EXT", root.getResult());
        assertEquals(response.getTags(), root.getResult());

        Map<String, String> data = root.getData().getDataInOut();
        assertEquals("EVT-1", data.get("eventId"));
        assertEquals("KAFKA", data.get("source"));
        assertEquals("valor-punto", data.get("dottedKey"));
        assertEquals("NO-RESUELTO", data.get("missing"));
        assertEquals("KAFKA", data.get("origin"));

        assertTrue(root.getResolutions().get("data_in_out_missing").isFallback());
        assertNotNull(root.getResolutions().get("data_in_out_missing").getError());
        assertFalse(root.getResolutions().get("data_in_out_eventId").isFallback());
        assertEquals("NO-RESUELTO", byCode(BRIDGE_EXTERNAL_EVENT).getFields().get("data_in_out_missing"));
        assertEquals(StatusEnum.INTERNAL_SUCCESS,
                byCode(BRIDGE_EXTERNAL_EVENT).getFields().get(PROCESS_STATUS));

        List<FlowWeaverResponse> normalized = byCodeAll(NORMALIZE_EVENT);
        assertEquals(2, normalized.size());
        FlowWeaverResponse normalizeExit = normalized.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .findFirst().orElseThrow();
        assertEquals("DYNAMIC", normalizeExit.getRequestDTO().getMode());
        assertEquals("EVT-1", normalizeExit.getRequestDTO().getDescription());
        assertEquals("EVT-1", normalizeExit.getRequestDTO().getResult());

        assertAsyncThreads();
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void legacyMapWithoutDynamicConfigUsesTheLibraryErrorIdentity() {
        assertEquals("evt-1", mapper.legacyMap("EVT-1"));

        awaitResponses(2);

        FlowWeaverResponse error = responses.stream()
                .filter(rs -> "C_ERR#".equals(rs.getRequestDTO().getCode()))
                .findFirst().orElseThrow();
        assertEquals("ID_ERR#", error.getRequestDTO().getId());
        assertEquals("GC_ERR#", error.getRequestDTO().getGroup());
        assertEquals(StatusEnum.INTERNAL_ERROR, error.getFields().get(PROCESS_STATUS));
    }

    @Test
    void bridgeFailureResolvesExceptionMessageAndFlagsTheSnapshot() {
        UnmappableEventException thrown = assertThrows(UnmappableEventException.class,
                () -> bridge.bridgeFailure("EVT-NA"));

        awaitResponses(1);

        FlowWeaverResponse failed = byCode(BRIDGE_EXTERNAL_EVENT);
        assertEquals(Phase.EXIT, failed.getRequestDTO().getPhase());
        assertEquals("SOURCE_FAILURE", failed.getRequestDTO().getStatus());
        assertEquals(thrown.getMessage(), failed.getRequestDTO().getResult());
        assertTrue(failed.getMethodSnapshotDTO().isException());
        assertEquals("bridgeFailure", failed.getMethodSnapshotDTO().getMethodName());
    }

    private static IncomingEvent event(String eventId) {
        return new IncomingEvent(eventId, "payload", "KAFKA", Map.of("campo.conPunto", "valor-punto"));
    }
}
