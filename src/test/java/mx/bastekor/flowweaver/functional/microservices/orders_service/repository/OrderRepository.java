package mx.bastekor.flowweaver.functional.microservices.orders_service.repository;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderResponse;
import org.springframework.stereotype.Component;

@Component
public class OrderRepository {

    @AuditTrail(
            businessLogCode = OrderConstants.CREATE_ORDER,
            code = OrderConstants.SAVE_ORDER,
            defaultValue = "guardado"
    )
    public String save(OrderResponse response) {
        return "DB-" + response.getOrderId();
    }
}
