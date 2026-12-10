package mx.bastekor.flowweaver.functional.batchs.invoice_batch.writer;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants;
import org.springframework.stereotype.Component;

@Component("invoiceBatchNotificationGateway")
public class InvoiceNotificationGateway {

    @AuditTrail(
            businessLogCode = InvoiceBatchConstants.PROCESS_INVOICE_BATCH,
            code = InvoiceBatchConstants.NOTIFY_INVOICE,
            defaultValue = "notificada",
            dataInOut = {
                    @DataParam(key = "invoiceId", value = "args[0]", defaultValue = "SIN-ID")
            }
    )
    public String notifyInvoice(String invoiceId) {
        return "NOTIFICADA-" + invoiceId;
    }
}
