package mx.bastekor.flowweaver.functional.batchs.invoice_batch.processor;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.Invoice;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.exception.InvalidInvoiceException;
import org.springframework.stereotype.Service;

@Service("invoiceBatchValidator")
public class InvoiceValidator {

    @AuditTrail(
            businessLogCode = InvoiceBatchConstants.PROCESS_INVOICE_BATCH,
            code = InvoiceBatchConstants.VALIDATE_INVOICE,
            description = "args[0].id",
            defaultDescription = "Sin factura",
            value = "response",
            defaultValue = "NO-VALIDA",
            exception = "exception.message",
            defaultException = "Factura inválida",
            dataIn = {
                    @DataParam(key = "invoiceId", value = "args[0].id", defaultValue = "SIN-ID")
            },
            dataOut = {
                    @DataParam(key = "validated", value = "response", defaultValue = "NO")
            }
    )
    public String validate(Invoice invoice) {
        if (invoice.getAmount() == null || invoice.getAmount().signum() <= 0
                || invoice.getId().startsWith("BAD")) {
            throw new InvalidInvoiceException("Factura inválida: " + invoice.getId());
        }
        return "VALIDADA-" + invoice.getId();
    }
}
