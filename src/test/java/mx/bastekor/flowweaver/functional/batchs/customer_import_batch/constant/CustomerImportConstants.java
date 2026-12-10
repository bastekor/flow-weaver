package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class CustomerImportConstants {

    public static final String GROUP = "CUSTOMER-IMPORT";
    public static final String IMPORT_CUSTOMERS = "IMPORT-CUSTOMERS";
    public static final String RETRY_IMPORT = "RETRY-IMPORT";
    public static final String PARSE_CUSTOMER_ROW = "PARSE-CUSTOMER-ROW";
    public static final String CHECK_DUPLICATE = "CHECK-DUPLICATE";
    public static final String SAVE_CUSTOMER = "SAVE-CUSTOMER";
    public static final String REPORT_IMPORT = "REPORT-IMPORT";
    public static final String LEGACY_NORMALIZE = "LEGACY-NORMALIZE";

    public static final String DEFAULT_DESCRIPTION = "Carga masiva de clientes";
    public static final String DEFAULT_VALUE = "SIN-RESULTADO";
    public static final String DEFAULT_EXCEPTION = "Fallo en la carga";
}
