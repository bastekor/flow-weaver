package mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    private String id;
    private BigDecimal amount;
}
