package mx.bastekor.flowweaver.functional.microservices.orders_service.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.microservices.orders_service.exception.InsufficientStockException;
import mx.bastekor.flowweaver.functional.microservices.orders_service.constant.OrderConstants;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderItem;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderRequest;
import org.springframework.stereotype.Service;

@Service
public class InventoryService {

    @AuditTrail(
            businessLogCode = OrderConstants.CREATE_ORDER,
            code = OrderConstants.RESERVE_STOCK,
            description = "args[0].items[0].sku",
            defaultDescription = "Sin artículos",
            value = "response",
            defaultValue = "SIN-RESERVA",
            exception = "exception.message",
            defaultException = "Fallo al reservar",
            dataIn = {
                    @DataParam(key = "sku", value = "args[0].items[0].sku", defaultValue = "SIN-SKU")
            },
            dataOut = {
                    @DataParam(key = "reserved", value = "response", defaultValue = "NO")
            }
    )
    public String reserveStock(OrderRequest request) {
        OrderItem first = request.getItems().get(0);
        if (first.getQuantity() > 10) {
            throw new InsufficientStockException("Stock insuficiente para " + first.getSku());
        }
        return "RESERVADO-" + first.getSku();
    }
}
