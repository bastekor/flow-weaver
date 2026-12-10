package mx.bastekor.flowweaver.functional.microservices.orders_service.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderItem;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class PricingService {

    @AuditTrail(
            businessLogCode = OrderConstants.CREATE_ORDER,
            code = OrderConstants.CALCULATE_TOTAL,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public BigDecimal calculateTotal(OrderRequest request) {
        return request.getItems().stream()
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** DYNAMIC sin entrada en la configuración: fuerza el DTO por default de la librería. */
    @AuditTrail(
            businessLogCode = OrderConstants.CREATE_ORDER,
            code = OrderConstants.LEGACY_DISCOUNT,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public BigDecimal legacyDiscount(String customerId) {
        return BigDecimal.ONE;
    }
}
