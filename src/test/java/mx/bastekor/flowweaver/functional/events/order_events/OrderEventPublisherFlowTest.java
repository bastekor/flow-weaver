package mx.bastekor.flowweaver.functional.events.order_events;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.events.order_events.dto.OrderPlacedEvent;
import mx.bastekor.flowweaver.functional.events.order_events.exception.EventStoreException;
import mx.bastekor.flowweaver.functional.events.order_events.service.OrderEventPublisher;
import mx.bastekor.flowweaver.functional.events.order_events.service.OrderEventStore;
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

import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.GROUP;
import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.NOTIFY_ORDER_EVENT;
import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.PUBLISH_ORDER_EVENT;
import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.REPLAY_ORDER_EVENT;
import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.STORE_ORDER_EVENT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=6",
        "flow-weaver.frame.show-errors=true"
})
class OrderEventPublisherFlowTest {

    @MockBean
    private IFlowWeaverAspectService aspectService;

    @Autowired
    private OrderEventPublisher publisher;

    @Autowired
    private OrderEventStore store;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        Mockito.reset(aspectService);
        store.reset();
    }

    @Test
    void publishPublishesOneRootAndReachesTheAsyncListenerAudits() {
        assertEquals("PUBLISHED-ORD-1", publisher.publish(event("ORD-1")));
        store.awaitProcessed();

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, timeout(5000).times(4)).processAuditTrail(atCaptor.capture());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(PUBLISH_ORDER_EVENT, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(Mode.MERGED, root.getBusinessLog().mode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertTrue(root.getExitSignature().contains("_fields"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        Map<String, Long> counts = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(Set.of(STORE_ORDER_EVENT, NOTIFY_ORDER_EVENT), counts.keySet());
        counts.forEach((code, count) -> assertEquals(2L, count, code));

        audits.forEach(audit -> {
            assertNotNull(audit.getCorrelationId());
            assertTrue(PUBLISH_ORDER_EVENT.equals(audit.getBusinessLogCode())
                    || audit.getBusinessLogCode().startsWith("BL#"), audit.getBusinessLogCode());
            assertFalse(audit.getGroup().isBlank());
        });

        assertEquals(1, store.received());
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void replayPublishesOnlyTheRootAndClearsTheContext() {
        assertEquals("REPLAY-ORD-2", publisher.replay("ORD-2"));

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(0)).processAuditTrail(Mockito.any());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(REPLAY_ORDER_EVENT, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void publishFailurePropagatesAndMarksTheRootAsFailure() {
        EventStoreException thrown = assertThrows(EventStoreException.class,
                () -> publisher.publishFailure("ORD-NA"));

        assertEquals("Evento inválido: ORD-NA", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(0)).processAuditTrail(Mockito.any());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Evento inválido"));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    private static OrderPlacedEvent event(String orderId) {
        return new OrderPlacedEvent(orderId, "CLI-123", "SKU-1", Map.of("campo.conPunto", "valor-punto"));
    }
}
