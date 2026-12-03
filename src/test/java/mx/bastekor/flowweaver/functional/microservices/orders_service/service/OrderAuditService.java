package mx.bastekor.flowweaver.functional.microservices.orders_service.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants;
import org.springframework.stereotype.Service;

@Service
public class OrderAuditService {

    /** businessLogCode vacío: la librería crea un BusinessLog automático BL# y lo limpia al terminar. */
    @AuditTrail(
            code = OrderConstants.RECORD_AUDIT,
            defaultValue = "auditado",
            dataIn = {
                    @DataParam(key = "orderId", value = "args[0]", defaultValue = "SIN-ID")
            }
    )
    public String record(String orderId) {
        return "AUDIT-" + orderId;
    }
}
