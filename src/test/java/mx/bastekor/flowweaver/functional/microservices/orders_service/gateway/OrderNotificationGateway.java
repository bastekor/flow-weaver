package mx.bastekor.flowweaver.functional.microservices.orders_service.gateway;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderResponse;
import org.springframework.stereotype.Component;

@Component
public class OrderNotificationGateway {

    @AuditTrail(
            businessLogCode = OrderConstants.CREATE_ORDER,
            code = OrderConstants.SEND_CONFIRMATION,
            defaultValue = "notificado",
            dataInOut = {
                    @DataParam(key = "orderId", value = "args[0].orderId", defaultValue = "SIN-ID"),
                    @DataParam(key = "customerId", value = "args[0].customerId", defaultValue = "SIN-CLIENTE")
            }
    )
    public String sendConfirmation(OrderResponse response) {
        return "NOTIFICADO-" + response.getOrderId();
    }
}
