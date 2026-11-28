package mx.bastekor.flowweaver.functional.events.order_events.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderPlacedEvent {

    private String orderId;
    private String customerId;
    private String sku;
    private Map<String, String> metadata;
}
