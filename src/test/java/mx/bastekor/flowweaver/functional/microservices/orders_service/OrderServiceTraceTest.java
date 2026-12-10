package mx.bastekor.flowweaver.functional.microservices.orders_service;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.microservices.orders_service.exception.OrderNotFoundException;
import mx.bastekor.flowweaver.functional.microservices.orders_service.controller.OrderController;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderItem;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderRequest;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderResponse;
import mx.bastekor.flowweaver.functional.microservices.orders_service.service.PricingService;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.handler.LoggingFlowWeaverResultHandler;
import mx.bastekor.flowweaver.util.FlowWeaverTemplateResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.CALCULATE_TOTAL;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.CREATE_ORDER;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.SEND_CONFIRMATION;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=6",
        "flow-weaver.frame.show-errors=true",
        "flow-weaver.business-logs.CREATE-ORDER.group=ORDERS-CONFIG",
        "flow-weaver.business-logs.CREATE-ORDER.code=CREATE-ORDER",
        "flow-weaver.business-logs.CREATE-ORDER.mode=MERGED",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[0].key=customerId",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[0].value=args[0].customerId",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[0].default-value=ANONIMO",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[1].key=lastSku",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[1].value=request.items[-1].sku",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[1].default-value=SIN-SKU",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[2].key=dottedKey",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[2].value=request.metadata[\"campo.conPunto\"]",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[2].default-value=SIN-METADATO",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[3].key=missing",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[3].value=request.noExiste",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[3].default-value=NO-RESUELTO",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[4].key=source",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[4].value=args[0].customerId",
        "flow-weaver.business-logs.CREATE-ORDER.data-in-out[4].default-value=ORIGEN-DESCONOCIDO",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.group=ORDERS-CONFIG",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.business-log-code=CREATE-ORDER",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.code=CALCULATE-TOTAL",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.mode=DYNAMIC",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.description=request.customerId",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.default-description=Tarifa calculada",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.value=response",
        "flow-weaver.audit-trails.CALCULATE-TOTAL.default-value=0"
})
class OrderServiceTraceTest {

    @MockBean
    private FlowWeaverResultHandler handler;

    @Autowired
    private OrderController controller;

    @Autowired
    private PricingService pricingService;

    @Autowired
    private FlowWeaverFrameProperties frameProperties;

    @Autowired
    private FlowWeaverTemplateResolver templateResolver;

    private final List<FlowWeaverResponse> responses = new CopyOnWriteArrayList<>();
    private final List<String> threads = new CopyOnWriteArrayList<>();
    private CountDownLatch latch;
    private LoggingFlowWeaverResultHandler delegate;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        responses.clear();
        threads.clear();
        Mockito.reset(handler);
        delegate = new LoggingFlowWeaverResultHandler(frameProperties, templateResolver);
        doAnswer(invocation -> {
            FlowWeaverResponse rs = invocation.getArgument(0);
            responses.add(rs);
            threads.add(Thread.currentThread().getName());
            latch.countDown();
            delegate.handle(rs);
            return null;
        }).when(handler).handle(any(FlowWeaverResponse.class));
    }

    @Test
    void createOrder_resolvesExpressionsFallbacksAndMergedConfig() {
        latch = new CountDownLatch(11);

        OrderResponse response = controller.createOrder(request("CLI-123", 2));

        assertNotNull(response.getOrderId());
        await();

        RequestDTO root = byCode(CREATE_ORDER).getRequestDTO();
        assertEquals(Phase.EXIT, root.getPhase());
        assertEquals("SOURCE_SUCCESS", root.getStatus());
        assertEquals("MERGED", root.getMode());
        assertEquals("ORDERS-CONFIG", root.getGroup());
        assertEquals("CLI-123", root.getDescription());
        assertEquals(response.getOrderId(), root.getResult());

        Map<String, String> data = root.getData().getDataInOut();
        assertEquals("CLI-123", data.get("customerId"));
        assertEquals("SKU-2", data.get("lastSku"));
        assertEquals("valor-punto", data.get("dottedKey"));
        assertEquals("NO-RESUELTO", data.get("missing"));
        assertEquals("CLI-123", data.get("source"));

        assertTrue(root.getResolutions().get("data_in_out_missing").isFallback());
        assertNotNull(root.getResolutions().get("data_in_out_missing").getError());
        assertFalse(root.getResolutions().get("data_in_out_customerId").isFallback());
        assertEquals("NO-RESUELTO", byCode(CREATE_ORDER).getFields().get("data_in_out_missing"));
        assertEquals(StatusEnum.INTERNAL_SUCCESS, byCode(CREATE_ORDER).getFields().get(PROCESS_STATUS));

        List<FlowWeaverResponse> pricing = byCodeAll(CALCULATE_TOTAL);
        assertEquals(2, pricing.size());
        FlowWeaverResponse pricingExit = pricing.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .findFirst().orElseThrow();
        assertEquals("DYNAMIC", pricingExit.getRequestDTO().getMode());
        assertEquals("CLI-123", pricingExit.getRequestDTO().getDescription());
        assertEquals("50.0", pricingExit.getRequestDTO().getResult());

        List<FlowWeaverResponse> notifications = byCodeAll(SEND_CONFIRMATION);
        assertEquals(2, notifications.size());
        Map<String, String> entryData = notifications.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.ENTRY)
                .findFirst().orElseThrow().getRequestDTO().getData().getDataInOut();
        Map<String, String> exitData = notifications.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .findFirst().orElseThrow().getRequestDTO().getData().getDataInOut();
        assertEquals(response.getOrderId(), entryData.get("orderId"));
        assertEquals("CLI-123", entryData.get("customerId"));
        assertEquals(response.getOrderId(), exitData.get("orderId"));
        assertNullData(notifications.get(0));

        assertTrue(threads.stream().allMatch(name -> name.startsWith("flow-weaver-")));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void legacyDiscount_withoutDynamicConfigUsesTheLibraryErrorIdentity() {
        latch = new CountDownLatch(2);

        assertEquals(BigDecimal.ONE, pricingService.legacyDiscount("CLI-1"));
        await();

        FlowWeaverResponse error = responses.stream()
                .filter(rs -> "C_ERR#".equals(rs.getRequestDTO().getCode()))
                .findFirst().orElseThrow();
        assertEquals("ID_ERR#", error.getRequestDTO().getId());
        assertEquals("GC_ERR#", error.getRequestDTO().getGroup());
        assertEquals(StatusEnum.INTERNAL_ERROR, error.getFields().get(PROCESS_STATUS));
    }

    @Test
    void cancelOrder_failureResolvesExceptionMessageAndFlagsTheSnapshot() {
        latch = new CountDownLatch(1);

        assertThrows(OrderNotFoundException.class, () -> controller.cancelOrder("ORD-NA"));
        await();

        FlowWeaverResponse failed = byCode("CANCEL-ORDER");
        assertEquals(Phase.EXIT, failed.getRequestDTO().getPhase());
        assertEquals("SOURCE_FAILURE", failed.getRequestDTO().getStatus());
        assertEquals("Pedido no encontrado: ORD-NA", failed.getRequestDTO().getResult());
        assertTrue(failed.getMethodSnapshotDTO().isException());
        assertEquals("cancelOrder", failed.getMethodSnapshotDTO().getMethodName());
    }

    private void assertNullData(FlowWeaverResponse notification) {
        assertFalse(notification.getRequestDTO().getData().getDataIn() != null
                || notification.getRequestDTO().getData().getDataOut() != null);
    }

    private FlowWeaverResponse byCode(String code) {
        List<FlowWeaverResponse> found = byCodeAll(code);
        assertEquals(1, found.size(), code);
        return found.get(0);
    }

    private List<FlowWeaverResponse> byCodeAll(String code) {
        return responses.stream()
                .filter(rs -> rs.getRequestDTO() != null && code.equals(rs.getRequestDTO().getCode()))
                .toList();
    }

    private void await() {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS), "No se recibieron todos los eventos asíncronos");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrumpido mientras se esperaban los eventos", e);
        }
    }

    private static OrderRequest request(String customerId, int quantity) {
        return new OrderRequest(
                customerId,
                List.of(new OrderItem("SKU-1", 1, new BigDecimal("25.00")),
                        new OrderItem("SKU-2", quantity, new BigDecimal("12.50"))),
                Map.of("campo.conPunto", "valor-punto")
        );
    }
}
