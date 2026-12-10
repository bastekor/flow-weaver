package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.writer;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.CustomerRow;
import org.springframework.stereotype.Component;

@Component("customerImportWriter")
public class CustomerImportWriter {

    @AuditTrail(
            businessLogCode = CustomerImportConstants.IMPORT_CUSTOMERS,
            code = CustomerImportConstants.SAVE_CUSTOMER,
            defaultValue = "guardado"
    )
    public String save(CustomerRow row) {
        return "DB-" + row.getEmail();
    }
}
