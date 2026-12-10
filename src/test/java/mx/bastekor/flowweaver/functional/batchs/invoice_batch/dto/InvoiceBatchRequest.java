package mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceBatchRequest {

    private String tenantId;
    private List<Invoice> invoices;
    private Map<String, String> metadata;
}
