package mx.bastekor.flowweaver.functional.events.order_events;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.events.order_events.dto.OrderPlacedEvent;
import mx.bastekor.flowweaver.functional.events.order_events.exception.EventStoreException;
import mx.bastekor.flowweaver.functional.events.order_events.service.LegacyEventMapper;
import mx.bastekor.flowweaver.functional.events.order_events.service.OrderEventPublisher;
import mx.bastekor.flowweaver.functional.events.order_events.service.OrderEventStore;
import mx.bastekor.flowweaver.functional.support.AbstractTraceTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.PUBLISH_ORDER_EVENT;
import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.STORE_ORDER_EVENT;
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
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.group=EVENT-CONFIG",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.code=PUBLISH-ORDER-EVENT",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.mode=MERGED",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[0].key=orderId",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[0].value=event.orderId",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[0].default-value=SIN-ID",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[1].key=lastSku",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[1].value=event.sku",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[1].default-value=SIN-SKU",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[2].key=dottedKey",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[2].value=event.metadata[\"campo.conPunto\"]",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[2].default-value=SIN-METADATO",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[3].key=missing",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[3].value=event.noExiste",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[3].default-value=NO-RESUELTO",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[4].key=source",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[4].value=event.customerId",
        "flow-weaver.business-logs.PUBLISH-ORDER-EVENT.data-in-out[4].default-value=ORIGEN-DESCONOCIDO",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.group=EVENT-CONFIG",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.business-log-code=PUBLISH-ORDER-EVENT",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.code=STORE-ORDER-EVENT",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.mode=DYNAMIC",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.description=args[0].orderId",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.default-description=Evento sin id",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.value=response",
        "flow-weaver.audit-trails.STORE-ORDER-EVENT.default-value=SIN-EVENTO"
})
class OrderEventPublisherTraceTest extends AbstractTraceTest {

    @Autowired
    private OrderEventPublisher publisher;

    @Autowired
    private OrderEventStore store;

    @Autowired
    private LegacyEventMapper mapper;

    @Test
    void publishResolvesExpressionsAndDeliversAsyncListenerEvents() {
        publisher.publish(event("ORD-1"));
        store.awaitProcessed();

        awaitResponses(5);

        RequestDTO root = byCode(PUBLISH_ORDER_EVENT).getRequestDTO();
        assertEquals(Phase.EXIT, root.getPhase());
        assertEquals("SOURCE_SUCCESS", root.getStatus());
        assertEquals("MERGED", root.getMode());
        assertEquals("EVENT-CONFIG", root.getGroup());
        assertEquals("CLI-123", root.getDescription());

        Map<String, String> data = root.getData().getDataInOut();
        assertEquals("ORD-1", data.get("orderId"));
        assertEquals("SKU-1", data.get("lastSku"));
        assertEquals("valor-punto", data.get("dottedKey"));
        assertEquals("NO-RESUELTO", data.get("missing"));
        assertEquals("CLI-123", data.get("source"));

        assertTrue(root.getResolutions().get("data_in_out_missing").isFallback());
        assertNotNull(root.getResolutions().get("data_in_out_missing").getError());
        assertFalse(root.getResolutions().get("data_in_out_orderId").isFallback());
        assertEquals("NO-RESUELTO", byCode(PUBLISH_ORDER_EVENT).getFields().get("data_in_out_missing"));
        assertEquals(StatusEnum.INTERNAL_SUCCESS,
                byCode(PUBLISH_ORDER_EVENT).getFields().get(PROCESS_STATUS));

        List<FlowWeaverResponse> stored = byCodeAll(STORE_ORDER_EVENT);
        assertEquals(2, stored.size());
        FlowWeaverResponse storeExit = stored.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .findFirst().orElseThrow();
        assertEquals("DYNAMIC", storeExit.getRequestDTO().getMode());
        assertEquals("ORD-1", storeExit.getRequestDTO().getDescription());
        assertEquals("STORED-ORD-1", storeExit.getRequestDTO().getResult());
        assertNotNull(root.getId());
        assertNotNull(storeExit.getRequestDTO().getId());
        assertEquals("EVENT-CONFIG", storeExit.getRequestDTO().getGroup());

        assertAsyncThreads();
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void legacyMapWithoutDynamicConfigUsesTheLibraryErrorIdentity() {
        assertEquals("ord-1", mapper.legacyMap("ORD-1"));

        awaitResponses(2);

        FlowWeaverResponse error = responses.stream()
                .filter(rs -> "C_ERR#".equals(rs.getRequestDTO().getCode()))
                .findFirst().orElseThrow();
        assertEquals("ID_ERR#", error.getRequestDTO().getId());
        assertEquals("GC_ERR#", error.getRequestDTO().getGroup());
        assertEquals(StatusEnum.INTERNAL_ERROR, error.getFields().get(PROCESS_STATUS));
    }

    @Test
    void publishFailureResolvesExceptionMessageAndFlagsTheSnapshot() {
        EventStoreException thrown = assertThrows(EventStoreException.class,
                () -> publisher.publishFailure("ORD-NA"));

        awaitResponses(1);

        FlowWeaverResponse failed = byCode(PUBLISH_ORDER_EVENT);
        assertEquals(Phase.EXIT, failed.getRequestDTO().getPhase());
        assertEquals("SOURCE_FAILURE", failed.getRequestDTO().getStatus());
        assertEquals(thrown.getMessage(), failed.getRequestDTO().getResult());
        assertTrue(failed.getMethodSnapshotDTO().isException());
        assertEquals("publishFailure", failed.getMethodSnapshotDTO().getMethodName());
    }

    private static OrderPlacedEvent event(String orderId) {
        return new OrderPlacedEvent(orderId, "CLI-123", "SKU-1", Map.of("campo.conPunto", "valor-punto"));
    }
}
