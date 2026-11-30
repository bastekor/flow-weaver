package mx.bastekor.flowweaver.functional.batchs.customer_import_batch;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.job.CustomerImportBatch;
import mx.bastekor.flowweaver.functional.support.AbstractHandlerRetryTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-attempts=3",
        "flow-weaver.behavior.print-fallback=true",
        "flow-weaver.frame.output-mode=SINGLE_LINE",
        "flow-weaver.frame.entry-separator=;",
        "flow-weaver.frame.pair-separator=:"
})
class CustomerImportBatchHandlerRetryTest extends AbstractHandlerRetryTest {

    @Autowired
    private CustomerImportBatch batch;

    @Override
    protected Object executeHealthyFlow() {
        return batch.retry("CSV");
    }
}
