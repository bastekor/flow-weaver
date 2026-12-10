package mx.bastekor.flowweaver.functional.batchs.invoice_batch.reader;

import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.Invoice;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.InvoiceBatchRequest;
import org.springframework.stereotype.Component;

import java.util.List;

/** Lee los elementos del lote desde la petición; no genera eventos por sí mismo. */
@Component("invoiceReader")
public class InvoiceReader {

    public List<Invoice> read(InvoiceBatchRequest request) {
        return request.getInvoices();
    }
}
