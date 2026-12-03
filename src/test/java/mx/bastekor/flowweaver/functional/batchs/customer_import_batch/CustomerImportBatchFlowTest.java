package mx.bastekor.flowweaver.functional.batchs.customer_import_batch;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.job.CustomerImportBatch;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.CustomerRow;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.ImportRequest;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.ImportResponse;
import mx.bastekor.flowweaver.service.IFlowWeaverAspectService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.CHECK_DUPLICATE;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.GROUP;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.IMPORT_CUSTOMERS;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.PARSE_CUSTOMER_ROW;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.REPORT_IMPORT;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.SAVE_CUSTOMER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=6",
        "flow-weaver.frame.show-errors=true"
})
class CustomerImportBatchFlowTest {

    @MockBean
    private IFlowWeaverAspectService aspectService;

    @Autowired
    private CustomerImportBatch job;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        Mockito.reset(aspectService);
    }

    @Test
    void importCustomersPublishesOneRootAndTwoEventsPerRowStep() {
        ImportResponse response = job.importCustomers(request("CSV", false));

        assertNotNull(response.getReportId());
        assertEquals(2, response.getImported());
        assertEquals(0, response.getSkipped());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(14)).processAuditTrail(atCaptor.capture());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(IMPORT_CUSTOMERS, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(Mode.MERGED, root.getBusinessLog().mode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertTrue(root.getExitSignature().contains("_fields"));
        assertTrue(root.getResponse().contains("imported"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        Map<String, Long> counts = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(Set.of(PARSE_CUSTOMER_ROW, CHECK_DUPLICATE, SAVE_CUSTOMER, REPORT_IMPORT), counts.keySet());
        assertEquals(4L, counts.get(PARSE_CUSTOMER_ROW));
        assertEquals(4L, counts.get(CHECK_DUPLICATE));
        assertEquals(4L, counts.get(SAVE_CUSTOMER));
        assertEquals(2L, counts.get(REPORT_IMPORT));

        audits.forEach(audit -> {
            assertEquals(root.getCorrelationId(), audit.getCorrelationId());
            assertEquals(IMPORT_CUSTOMERS, audit.getBusinessLogCode());
            assertEquals(GROUP, audit.getGroup());
            assertEquals(StatusEnum.SOURCE_SUCCESS, audit.getStatus());
        });

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void duplicateRowIsSkippedButTheBatchRootRemainsSuccessful() {
        ImportResponse response = job.importCustomers(request("CSV", true));

        assertEquals(1, response.getImported());
        assertEquals(1, response.getSkipped());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(12)).processAuditTrail(atCaptor.capture());

        assertEquals(StatusEnum.SOURCE_SUCCESS, blCaptor.getValue().getStatus());

        AuditTrailContainer failedDuplicate = atCaptor.getAllValues().stream()
                .filter(a -> CHECK_DUPLICATE.equals(a.getCode()))
                .filter(a -> a.getResponse() != null)
                .filter(a -> a.getStatus() == StatusEnum.SOURCE_FAILURE)
                .findFirst().orElseThrow();
        assertTrue(failedDuplicate.getResponse().contains("Cliente duplicado"));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void importFailurePropagatesFailureAndClearsContext() {
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> job.importFailure("CSV-NA"));

        assertEquals("Fuente no disponible: CSV-NA", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(0)).processAuditTrail(Mockito.any());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Fuente no disponible"));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    private static ImportRequest request(String source, boolean duplicate) {
        return new ImportRequest(
                source,
                List.of(new CustomerRow(1, "Ana", "ana@test.com"),
                        new CustomerRow(2, "Beto", duplicate ? "ana@test.com" : "beto@test.com")),
                Map.of("campo.conPunto", "valor-punto")
        );
    }
}
