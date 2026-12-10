package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.processor;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants;
import org.springframework.stereotype.Service;

@Service("customerImportNormalizer")
public class CustomerNormalizer {

    /** DYNAMIC sin entrada en la configuración: fuerza el DTO por default de la librería. */
    @AuditTrail(
            businessLogCode = CustomerImportConstants.IMPORT_CUSTOMERS,
            code = CustomerImportConstants.LEGACY_NORMALIZE,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public String legacyNormalize(String value) {
        return value.toLowerCase();
    }
}
