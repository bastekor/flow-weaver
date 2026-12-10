package mx.bastekor.flowweaver.functional.batchs.invoice_batch.job;

import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.Invoice;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.InvoiceBatchRequest;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.InvoiceBatchResponse;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.exception.InvalidInvoiceException;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.processor.InvoiceTaxCalculator;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.processor.InvoiceValidator;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.reader.InvoiceReader;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.writer.InvoiceBatchRepository;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.writer.InvoiceNotificationGateway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.DEFAULT_DESCRIPTION;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.DEFAULT_EXCEPTION;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.DEFAULT_VALUE;

@Service("invoiceBatchJob")
public class InvoiceBatchJob {

    @Autowired
    private InvoiceReader reader;

    @Autowired
    private InvoiceValidator validator;

    @Autowired
    private InvoiceTaxCalculator calculator;

    @Autowired
    private InvoiceBatchRepository repository;

    @Autowired
    private InvoiceNotificationGateway gateway;

    @BusinessLog(
            group = InvoiceBatchConstants.GROUP,
            code = InvoiceBatchConstants.PROCESS_INVOICE_BATCH,
            mode = Mode.MERGED,
            description = "request.tenantId",
            defaultDescription = DEFAULT_DESCRIPTION,
            value = "response.processed",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public InvoiceBatchResponse process(InvoiceBatchRequest request) {
        int processed = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (Invoice invoice : reader.read(request)) {
            validator.validate(invoice);
            total = total.add(calculator.calculate(invoice));
            repository.save(invoice.getId());
            gateway.notifyInvoice(invoice.getId());
            processed++;
        }
        return new InvoiceBatchResponse("BATCH-1", processed, total);
    }

    @BusinessLog(
            group = InvoiceBatchConstants.GROUP,
            code = InvoiceBatchConstants.REPROCESS_INVOICE,
            value = "response",
            defaultValue = DEFAULT_VALUE
    )
    public String reprocess(String invoiceId) {
        return "REPROCESADA-" + invoiceId;
    }

    @BusinessLog(
            group = InvoiceBatchConstants.GROUP,
            code = InvoiceBatchConstants.PROCESS_INVOICE_BATCH,
            mode = Mode.MERGED,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public String processFailure(String invoiceId) {
        throw new InvalidInvoiceException("Factura inválida: " + invoiceId);
    }
}
