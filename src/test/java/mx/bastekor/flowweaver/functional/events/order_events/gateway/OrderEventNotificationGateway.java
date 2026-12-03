package mx.bastekor.flowweaver.functional.events.order_events.gateway;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants;
import mx.bastekor.flowweaver.functional.events.order_events.dto.OrderPlacedEvent;
import org.springframework.stereotype.Component;

@Component("orderEventNotificationGateway")
public class OrderEventNotificationGateway {

    @AuditTrail(
            businessLogCode = OrderEventConstants.PUBLISH_ORDER_EVENT,
            code = OrderEventConstants.NOTIFY_ORDER_EVENT,
            defaultValue = "notificado",
            dataInOut = {
                    @DataParam(key = "orderId", value = "args[0].orderId", defaultValue = "SIN-ID")
            }
    )
    public String send(OrderPlacedEvent event) {
        return "NOTIFICADO-" + event.getOrderId();
    }
}
