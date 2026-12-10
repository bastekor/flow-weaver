package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.writer;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants;
import org.springframework.stereotype.Component;

@Component("importReportGateway")
public class ImportReportGateway {

    @AuditTrail(
            businessLogCode = CustomerImportConstants.IMPORT_CUSTOMERS,
            code = CustomerImportConstants.REPORT_IMPORT,
            defaultValue = "reportado",
            dataInOut = {
                    @DataParam(key = "skipped", value = "args[0]", defaultValue = "0")
            }
    )
    public String report(int skipped) {
        return "REPORT-" + skipped;
    }
}
