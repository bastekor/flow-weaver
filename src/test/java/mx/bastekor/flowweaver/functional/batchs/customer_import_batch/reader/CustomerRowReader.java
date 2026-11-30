package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.reader;

import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.CustomerRow;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.ImportRequest;
import org.springframework.stereotype.Component;

import java.util.List;

/** Lee las filas del lote desde la petición; no genera eventos por sí mismo. */
@Component("customerRowReader")
public class CustomerRowReader {

    public List<CustomerRow> read(ImportRequest request) {
        return request.getRows();
    }
}
