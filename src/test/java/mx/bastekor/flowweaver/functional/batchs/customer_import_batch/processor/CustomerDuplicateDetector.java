package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.processor;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.CustomerRow;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.exception.DuplicateCustomerException;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

@Service("customerImportDuplicateDetector")
public class CustomerDuplicateDetector {

    private final Set<String> emails = new HashSet<>();

    public void clear() {
        emails.clear();
    }

    @AuditTrail(
            businessLogCode = CustomerImportConstants.IMPORT_CUSTOMERS,
            code = CustomerImportConstants.CHECK_DUPLICATE,
            mode = Mode.DYNAMIC,
            description = "args[0].email",
            defaultDescription = "Sin correo",
            value = "response",
            defaultValue = "NO-UNICO",
            exception = "exception.message",
            defaultException = "Cliente duplicado"
    )
    public String check(CustomerRow row) {
        if (!emails.add(row.getEmail())) {
            throw new DuplicateCustomerException("Cliente duplicado: " + row.getEmail());
        }
        return "UNICO-" + row.getEmail();
    }
}
