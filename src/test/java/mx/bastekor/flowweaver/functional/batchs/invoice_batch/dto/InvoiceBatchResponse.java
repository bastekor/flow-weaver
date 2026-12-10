package mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceBatchResponse {

    private String batchId;
    private int processed;
    private BigDecimal total;
}
