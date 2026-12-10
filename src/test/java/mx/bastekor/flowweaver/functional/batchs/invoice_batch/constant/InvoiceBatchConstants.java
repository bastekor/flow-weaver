package mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class InvoiceBatchConstants {

    public static final String GROUP = "INVOICE-BATCH";
    public static final String PROCESS_INVOICE_BATCH = "PROCESS-INVOICE-BATCH";
    public static final String REPROCESS_INVOICE = "REPROCESS-INVOICE";
    public static final String VALIDATE_INVOICE = "VALIDATE-INVOICE";
    public static final String CALCULATE_TAX = "CALCULATE-TAX";
    public static final String PERSIST_INVOICE = "PERSIST-INVOICE";
    public static final String NOTIFY_INVOICE = "NOTIFY-INVOICE";
    public static final String LEGACY_TAX = "LEGACY-TAX";

    public static final String DEFAULT_DESCRIPTION = "Lote de facturación";
    public static final String DEFAULT_VALUE = "SIN-RESULTADO";
    public static final String DEFAULT_EXCEPTION = "Fallo en el lote";
}
