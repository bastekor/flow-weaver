package mx.bastekor.flowweaver.functional.microservices.orders_service.service;

import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.microservices.orders_service.exception.OrderNotFoundException;
import mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderRequest;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderResponse;
import mx.bastekor.flowweaver.functional.microservices.orders_service.gateway.OrderNotificationGateway;
import mx.bastekor.flowweaver.functional.microservices.orders_service.repository.OrderRepository;
import mx.bastekor.flowweaver.functional.microservices.orders_service.util.OrderUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.DEFAULT_DESCRIPTION;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.DEFAULT_EXCEPTION;
import static mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants.DEFAULT_VALUE;

@Service
public class OrderService {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private PricingService pricingService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderNotificationGateway notificationGateway;

    @Autowired
    private OrderAuditService orderAuditService;

    @BusinessLog(
            group = OrderConstants.GROUP,
            code = OrderConstants.CREATE_ORDER,
            mode = Mode.MERGED,
            description = "request.customerId",
            defaultDescription = DEFAULT_DESCRIPTION,
            value = "response.orderId",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public OrderResponse createOrder(OrderRequest request) {
        inventoryService.reserveStock(request);
        BigDecimal total = pricingService.calculateTotal(request);

        OrderResponse response = new OrderResponse(
                OrderUtil.nextOrderId(),
                request.getCustomerId(),
                total,
                OrderConstants.STATUS_CONFIRMED,
                "Pedido confirmado"
        );

        orderRepository.save(response);
        notificationGateway.sendConfirmation(response);
        orderAuditService.record(response.getOrderId());
        return response;
    }

    @BusinessLog(
            group = OrderConstants.GROUP,
            code = OrderConstants.CANCEL_ORDER,
            value = "response.orderId",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public OrderResponse cancelOrder(String orderId) {
        throw new OrderNotFoundException("Pedido no encontrado: " + orderId);
    }

    /** Flujo mínimo usado por las pruebas de entrega/reintentos del handler. */
    @BusinessLog(
            group = OrderConstants.GROUP,
            code = OrderConstants.HEALTH_CHECK,
            value = "response",
            defaultValue = "DOWN"
    )
    public String health() {
        return "UP";
    }
}
