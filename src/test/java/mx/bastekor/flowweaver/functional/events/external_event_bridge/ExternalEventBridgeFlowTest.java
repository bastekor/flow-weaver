package mx.bastekor.flowweaver.functional.events.external_event_bridge;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.IncomingEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.NormalizedEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.exception.UnmappableEventException;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.service.ExternalEventBridge;
import mx.bastekor.flowweaver.service.IFlowWeaverAspectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.BRIDGE_EXTERNAL_EVENT;
import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.ENRICH_EVENT;
import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.FORWARD_EVENT;
import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.GROUP;
import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.NORMALIZE_EVENT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=6",
        "flow-weaver.frame.show-errors=true"
})
class ExternalEventBridgeFlowTest {

    @MockBean
    private IFlowWeaverAspectService aspectService;

    @Autowired
    private ExternalEventBridge bridge;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        Mockito.reset(aspectService);
    }

    @Test
    void bridgePublishesOneRootAndReachesNormalizeEnrichAndForwardAudits() {
        NormalizedEvent response = bridge.bridge(event("EVT-1", "  payload  "));

        assertEquals("EVT-1", response.getEventId());
        assertEquals("BASE,EXT", response.getTags());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(6)).processAuditTrail(atCaptor.capture());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(BRIDGE_EXTERNAL_EVENT, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(Mode.MERGED, root.getBusinessLog().mode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertTrue(root.getExitSignature().contains("_fields"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        Map<String, Long> counts = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(Set.of(NORMALIZE_EVENT, ENRICH_EVENT, FORWARD_EVENT), counts.keySet());
        counts.forEach((code, count) -> assertEquals(2L, count, code));

        audits.forEach(audit -> {
            assertEquals(root.getCorrelationId(), audit.getCorrelationId());
            assertEquals(BRIDGE_EXTERNAL_EVENT, audit.getBusinessLogCode());
            assertEquals(GROUP, audit.getGroup());
            assertEquals(StatusEnum.SOURCE_SUCCESS, audit.getStatus());
        });

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void blankPayloadPropagatesAndMarksTheTrailAsFailure() {
        UnmappableEventException thrown = assertThrows(UnmappableEventException.class,
                () -> bridge.bridge(event("EVT-2", "   ")));

        assertEquals("Payload vacío: EVT-2", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(2)).processAuditTrail(atCaptor.capture());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Payload vacío"));

        AuditTrailContainer exit = atCaptor.getAllValues().stream()
                .filter(a -> a.getResponse() != null)
                .findFirst().orElseThrow();
        assertEquals(NORMALIZE_EVENT, exit.getCode());
        assertEquals(StatusEnum.SOURCE_FAILURE, exit.getStatus());
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void bridgeFailurePropagatesFailureAndClearsContext() {
        UnmappableEventException thrown = assertThrows(UnmappableEventException.class,
                () -> bridge.bridgeFailure("EVT-NA"));

        assertEquals("Payload vacío: EVT-NA", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(0)).processAuditTrail(Mockito.any());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Payload vacío"));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    private static IncomingEvent event(String eventId, String payload) {
        return new IncomingEvent(eventId, payload, "KAFKA", Map.of("campo.conPunto", "valor-punto"));
    }
}
