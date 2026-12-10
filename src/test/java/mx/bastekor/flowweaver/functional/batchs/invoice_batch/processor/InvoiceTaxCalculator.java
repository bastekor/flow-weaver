package mx.bastekor.flowweaver.functional.batchs.invoice_batch.processor;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.Invoice;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service("invoiceBatchTaxCalculator")
public class InvoiceTaxCalculator {

    @AuditTrail(
            businessLogCode = InvoiceBatchConstants.PROCESS_INVOICE_BATCH,
            code = InvoiceBatchConstants.CALCULATE_TAX,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public BigDecimal calculate(Invoice invoice) {
        return invoice.getAmount().multiply(new BigDecimal("0.16")).setScale(2, RoundingMode.HALF_UP);
    }

    /** DYNAMIC sin entrada en la configuración: fuerza el DTO por default de la librería. */
    @AuditTrail(
            businessLogCode = InvoiceBatchConstants.PROCESS_INVOICE_BATCH,
            code = InvoiceBatchConstants.LEGACY_TAX,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public BigDecimal legacyTax(String invoiceId) {
        return BigDecimal.ONE;
    }
}
