package mx.bastekor.flowweaver.functional.batchs.invoice_batch.writer;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants;
import org.springframework.stereotype.Component;

@Component("invoiceBatchRepository")
public class InvoiceBatchRepository {

    @AuditTrail(
            businessLogCode = InvoiceBatchConstants.PROCESS_INVOICE_BATCH,
            code = InvoiceBatchConstants.PERSIST_INVOICE,
            defaultValue = "guardada"
    )
    public String save(String invoiceId) {
        return "DB-" + invoiceId;
    }
}
