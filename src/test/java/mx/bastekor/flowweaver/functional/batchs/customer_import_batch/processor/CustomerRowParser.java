package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.processor;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.CustomerRow;
import org.springframework.stereotype.Service;

@Service("customerImportRowParser")
public class CustomerRowParser {

    @AuditTrail(
            businessLogCode = CustomerImportConstants.IMPORT_CUSTOMERS,
            code = CustomerImportConstants.PARSE_CUSTOMER_ROW,
            description = "args[0].name",
            defaultDescription = "Sin nombre",
            value = "response.email",
            defaultValue = "SIN-EMAIL",
            dataIn = {
                    @DataParam(key = "line", value = "args[0].line", defaultValue = "0")
            }
    )
    public CustomerRow parse(CustomerRow row) {
        return new CustomerRow(row.getLine(), row.getName().trim(), row.getEmail().trim());
    }
}
