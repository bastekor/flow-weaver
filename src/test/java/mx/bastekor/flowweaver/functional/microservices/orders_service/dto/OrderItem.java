package mx.bastekor.flowweaver.functional.microservices.orders_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderItem {

    private String sku;
    private int quantity;
    private BigDecimal unitPrice;
}
