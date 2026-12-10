package mx.bastekor.flowweaver.functional.events.order_events.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants;
import org.springframework.stereotype.Service;

@Service("legacyOrderEventMapper")
public class LegacyEventMapper {

    /** DYNAMIC sin entrada en la configuración: fuerza el DTO por default de la librería. */
    @AuditTrail(
            businessLogCode = OrderEventConstants.PUBLISH_ORDER_EVENT,
            code = OrderEventConstants.LEGACY_EVENT_MAP,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public String legacyMap(String orderId) {
        return orderId.toLowerCase();
    }
}
