package mx.bastekor.flowweaver.functional.microservices.orders_service;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.microservices.orders_service.exception.InsufficientStockException;
import mx.bastekor.flowweaver.functional.microservices.orders_service.exception.OrderNotFoundException;
import mx.bastekor.flowweaver.functional.microservices.orders_service.controller.OrderController;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderItem;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderRequest;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderResponse;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.CALCULATE_TOTAL;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.CREATE_ORDER;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.GROUP;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.RECORD_AUDIT;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.RESERVE_STOCK;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.SAVE_ORDER;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.SEND_CONFIRMATION;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.STATUS_CONFIRMED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=6",
        "flow-weaver.frame.show-errors=true"
})
class OrderServiceFlowTest {

    @MockBean
    private IFlowWeaverAspectService aspectService;

    @Autowired
    private OrderController controller;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        Mockito.reset(aspectService);
    }

    @Test
    void createOrder_publishesOneRootAndTwoEventsPerAuditTrail() {
        OrderResponse response = controller.createOrder(request("CLI-123", 2, "SKU-1"));

        assertNotNull(response.getOrderId());
        assertEquals(STATUS_CONFIRMED, response.getStatus());
        assertEquals(new BigDecimal("50.00"), response.getTotal());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(10)).processAuditTrail(atCaptor.capture());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(CREATE_ORDER, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(Mode.MERGED, root.getBusinessLog().mode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertTrue(root.getExitSignature().contains("_fields"));
        assertTrue(root.getResponse().contains("orderId"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        Map<String, Long> counts = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(Set.of(RESERVE_STOCK, CALCULATE_TOTAL, SAVE_ORDER, SEND_CONFIRMATION, RECORD_AUDIT),
                counts.keySet());
        counts.forEach((code, count) -> assertEquals(2L, count, code));

        audits.forEach(audit -> {
            assertEquals(root.getCorrelationId(), audit.getCorrelationId());
            if (RECORD_AUDIT.equals(audit.getCode())) {
                assertTrue(audit.getBusinessLogCode().startsWith("BL#"));
                assertTrue(audit.getGroup().startsWith("GC#"));
            } else {
                assertEquals(CREATE_ORDER, audit.getBusinessLogCode());
                assertEquals(GROUP, audit.getGroup());
            }
        });

        Map<String, List<AuditTrailContainer>> byCode = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode));
        byCode.forEach((code, events) -> {
            List<AuditTrailContainer> entry = events.stream().filter(e -> e.getResponse() == null).toList();
            List<AuditTrailContainer> exit = events.stream().filter(e -> e.getResponse() != null).toList();
            assertEquals(1, entry.size(), code);
            assertEquals(1, exit.size(), code);
            assertEquals(StatusEnum.SOURCE_SUCCESS, entry.get(0).getStatus(), code);
            assertEquals(StatusEnum.SOURCE_SUCCESS, exit.get(0).getStatus(), code);
        });

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void createOrder_insufficientStockPropagatesAndMarksTheTrailAsFailure() {
        OrderRequest request = request("CLI-456", 99, "SKU-2");

        InsufficientStockException thrown = assertThrows(InsufficientStockException.class,
                () -> controller.createOrder(request));
        assertEquals("Stock insuficiente para SKU-2", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(2)).processAuditTrail(atCaptor.capture());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Stock insuficiente"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        AuditTrailContainer entry = audits.stream().filter(a -> a.getResponse() == null).findFirst().orElseThrow();
        AuditTrailContainer exit = audits.stream().filter(a -> a.getResponse() != null).findFirst().orElseThrow();
        assertEquals(RESERVE_STOCK, entry.getCode());
        assertEquals(RESERVE_STOCK, exit.getCode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, entry.getStatus());
        assertEquals(StatusEnum.SOURCE_FAILURE, exit.getStatus());
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void cancelOrder_unknownOrderPropagatesFailureAndClearsContext() {
        OrderNotFoundException thrown = assertThrows(OrderNotFoundException.class,
                () -> controller.cancelOrder("ORD-NA"));

        assertEquals("Pedido no encontrado: ORD-NA", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(0)).processAuditTrail(Mockito.any());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Pedido no encontrado"));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    private static OrderRequest request(String customerId, int quantity, String sku) {
        return new OrderRequest(
                customerId,
                List.of(new OrderItem(sku, quantity, new BigDecimal("25.00"))),
                Map.of("campo.conPunto", "valor-punto", "origen", "test")
        );
    }
}
