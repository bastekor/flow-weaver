package mx.bastekor.flowweaver.functional.microservices.orders_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {

    private String customerId;
    private List<OrderItem> items;
    private Map<String, String> metadata;
}
