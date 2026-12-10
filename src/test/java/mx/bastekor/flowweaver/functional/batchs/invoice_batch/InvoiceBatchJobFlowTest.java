package mx.bastekor.flowweaver.functional.batchs.invoice_batch;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.job.InvoiceBatchJob;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.Invoice;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.InvoiceBatchRequest;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.InvoiceBatchResponse;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.exception.InvalidInvoiceException;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.CALCULATE_TAX;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.GROUP;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.NOTIFY_INVOICE;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.PERSIST_INVOICE;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.PROCESS_INVOICE_BATCH;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.VALIDATE_INVOICE;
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
class InvoiceBatchJobFlowTest {

    @MockBean
    private IFlowWeaverAspectService aspectService;

    @Autowired
    private InvoiceBatchJob job;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        Mockito.reset(aspectService);
    }

    @Test
    void processPublishesOneRootAndTwoEventsPerBatchStep() {
        InvoiceBatchResponse response = job.process(request("TEN-1", "INV-1", "INV-2"));

        assertNotNull(response.getBatchId());
        assertEquals(2, response.getProcessed());
        assertEquals(new BigDecimal("24.00"), response.getTotal());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(16)).processAuditTrail(atCaptor.capture());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(PROCESS_INVOICE_BATCH, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(Mode.MERGED, root.getBusinessLog().mode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertTrue(root.getExitSignature().contains("_fields"));
        assertTrue(root.getResponse().contains("processed"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        Map<String, Long> counts = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(Set.of(VALIDATE_INVOICE, CALCULATE_TAX, PERSIST_INVOICE, NOTIFY_INVOICE), counts.keySet());
        counts.forEach((code, count) -> assertEquals(4L, count, code));

        audits.forEach(audit -> {
            assertEquals(root.getCorrelationId(), audit.getCorrelationId());
            assertEquals(PROCESS_INVOICE_BATCH, audit.getBusinessLogCode());
            assertEquals(GROUP, audit.getGroup());
        });

        Map<String, List<AuditTrailContainer>> byCode = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode));
        byCode.forEach((code, events) -> {
            assertEquals(2, events.stream().filter(e -> e.getResponse() == null).count(), code);
            assertEquals(2, events.stream().filter(e -> e.getResponse() != null).count(), code);
            events.forEach(event -> assertEquals(StatusEnum.SOURCE_SUCCESS, event.getStatus(), code));
        });

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void processInvalidInvoicePropagatesAndMarksTheTrailAsFailure() {
        InvoiceBatchRequest request = request("TEN-2", "BAD-1", "INV-9");

        InvalidInvoiceException thrown = assertThrows(InvalidInvoiceException.class,
                () -> job.process(request));
        assertEquals("Factura inválida: BAD-1", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(2)).processAuditTrail(atCaptor.capture());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Factura inválida"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        AuditTrailContainer entry = audits.stream().filter(a -> a.getResponse() == null).findFirst().orElseThrow();
        AuditTrailContainer exit = audits.stream().filter(a -> a.getResponse() != null).findFirst().orElseThrow();
        assertEquals(VALIDATE_INVOICE, entry.getCode());
        assertEquals(VALIDATE_INVOICE, exit.getCode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, entry.getStatus());
        assertEquals(StatusEnum.SOURCE_FAILURE, exit.getStatus());
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void reprocessUnknownInvoicePropagatesFailureAndClearsContext() {
        InvalidInvoiceException thrown = assertThrows(InvalidInvoiceException.class,
                () -> job.processFailure("BAD-NA"));

        assertEquals("Factura inválida: BAD-NA", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(0)).processAuditTrail(Mockito.any());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Factura inválida"));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    private static InvoiceBatchRequest request(String tenantId, String firstId, String secondId) {
        return new InvoiceBatchRequest(
                tenantId,
                List.of(new Invoice(firstId, new BigDecimal("100.00")),
                        new Invoice(secondId, new BigDecimal("50.00"))),
                Map.of("campo.conPunto", "valor-punto", "origen", "test")
        );
    }
}
