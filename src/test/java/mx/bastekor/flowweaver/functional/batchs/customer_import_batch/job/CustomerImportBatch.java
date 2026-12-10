package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.job;

import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.CustomerRow;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.ImportRequest;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.ImportResponse;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.exception.DuplicateCustomerException;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.processor.CustomerDuplicateDetector;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.processor.CustomerRowParser;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.reader.CustomerRowReader;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.writer.CustomerImportWriter;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.writer.ImportReportGateway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.DEFAULT_DESCRIPTION;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.DEFAULT_EXCEPTION;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.DEFAULT_VALUE;

@Service("customerImportBatch")
public class CustomerImportBatch {

    @Autowired
    private CustomerRowReader reader;

    @Autowired
    private CustomerRowParser parser;

    @Autowired
    private CustomerDuplicateDetector detector;

    @Autowired
    private CustomerImportWriter writer;

    @Autowired
    private ImportReportGateway reporter;

    @BusinessLog(
            group = CustomerImportConstants.GROUP,
            code = CustomerImportConstants.IMPORT_CUSTOMERS,
            mode = Mode.MERGED,
            description = "request.source",
            defaultDescription = DEFAULT_DESCRIPTION,
            value = "response.imported",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public ImportResponse importCustomers(ImportRequest request) {
        detector.clear();
        int imported = 0;
        int skipped = 0;
        for (CustomerRow row : reader.read(request)) {
            try {
                CustomerRow parsed = parser.parse(row);
                detector.check(parsed);
                writer.save(parsed);
                imported++;
            } catch (DuplicateCustomerException ignored) {
                skipped++;
            }
        }
        reporter.report(skipped);
        return new ImportResponse(imported, skipped, "RPT-1");
    }

    @BusinessLog(
            group = CustomerImportConstants.GROUP,
            code = CustomerImportConstants.RETRY_IMPORT,
            value = "response",
            defaultValue = DEFAULT_VALUE
    )
    public String retry(String source) {
        return "RETRY-" + source;
    }

    @BusinessLog(
            group = CustomerImportConstants.GROUP,
            code = CustomerImportConstants.IMPORT_CUSTOMERS,
            mode = Mode.MERGED,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public String importFailure(String source) {
        throw new IllegalStateException("Fuente no disponible: " + source);
    }
}
