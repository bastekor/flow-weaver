package mx.bastekor.flowweaver.functional.batchs.invoice_batch;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.job.InvoiceBatchJob;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.Invoice;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.InvoiceBatchRequest;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.dto.InvoiceBatchResponse;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.exception.InvalidInvoiceException;
import mx.bastekor.flowweaver.functional.batchs.invoice_batch.processor.InvoiceTaxCalculator;
import mx.bastekor.flowweaver.functional.support.AbstractTraceTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.CALCULATE_TAX;
import static mx.bastekor.flowweaver.functional.batchs.invoice_batch.constant.InvoiceBatchConstants.PROCESS_INVOICE_BATCH;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=6",
        "flow-weaver.frame.show-errors=true",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.group=INVOICE-CONFIG",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.code=PROCESS-INVOICE-BATCH",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.mode=MERGED",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[0].key=tenantId",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[0].value=request.tenantId",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[0].default-value=SIN-TENANT",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[1].key=lastInvoice",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[1].value=request.invoices[-1].id",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[1].default-value=SIN-FACTURA",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[2].key=dottedKey",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[2].value=request.metadata[\"campo.conPunto\"]",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[2].default-value=SIN-METADATO",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[3].key=missing",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[3].value=request.noExiste",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[3].default-value=NO-RESUELTO",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[4].key=source",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[4].value=request.tenantId",
        "flow-weaver.business-logs.PROCESS-INVOICE-BATCH.data-in-out[4].default-value=ORIGEN-DESCONOCIDO",
        "flow-weaver.audit-trails.CALCULATE-TAX.group=INVOICE-CONFIG",
        "flow-weaver.audit-trails.CALCULATE-TAX.business-log-code=PROCESS-INVOICE-BATCH",
        "flow-weaver.audit-trails.CALCULATE-TAX.code=CALCULATE-TAX",
        "flow-weaver.audit-trails.CALCULATE-TAX.mode=DYNAMIC",
        "flow-weaver.audit-trails.CALCULATE-TAX.description=args[0].id",
        "flow-weaver.audit-trails.CALCULATE-TAX.default-description=Factura calculada",
        "flow-weaver.audit-trails.CALCULATE-TAX.value=response",
        "flow-weaver.audit-trails.CALCULATE-TAX.default-value=0"
})
class InvoiceBatchJobTraceTest extends AbstractTraceTest {

    @Autowired
    private InvoiceBatchJob job;

    @Autowired
    private InvoiceTaxCalculator calculator;

    @Test
    void processResolvesExpressionsFallbacksAndMergedConfig() {
        InvoiceBatchResponse response = job.process(request("TEN-1"));

        awaitResponses(17);

        RequestDTO root = byCode(PROCESS_INVOICE_BATCH).getRequestDTO();
        assertEquals(Phase.EXIT, root.getPhase());
        assertEquals("SOURCE_SUCCESS", root.getStatus());
        assertEquals("MERGED", root.getMode());
        assertEquals("INVOICE-CONFIG", root.getGroup());
        assertEquals("TEN-1", root.getDescription());
        assertEquals(String.valueOf(response.getProcessed()), root.getResult());

        Map<String, String> data = root.getData().getDataInOut();
        assertEquals("TEN-1", data.get("tenantId"));
        assertEquals("INV-2", data.get("lastInvoice"));
        assertEquals("valor-punto", data.get("dottedKey"));
        assertEquals("NO-RESUELTO", data.get("missing"));
        assertEquals("TEN-1", data.get("source"));

        assertTrue(root.getResolutions().get("data_in_out_missing").isFallback());
        assertNotNull(root.getResolutions().get("data_in_out_missing").getError());
        assertFalse(root.getResolutions().get("data_in_out_tenantId").isFallback());
        assertEquals("NO-RESUELTO", byCode(PROCESS_INVOICE_BATCH).getFields().get("data_in_out_missing"));
        assertEquals(StatusEnum.INTERNAL_SUCCESS,
                byCode(PROCESS_INVOICE_BATCH).getFields().get(PROCESS_STATUS));

        List<FlowWeaverResponse> taxes = byCodeAll(CALCULATE_TAX);
        assertEquals(4, taxes.size());
        List<FlowWeaverResponse> taxExits = taxes.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .toList();
        assertEquals(2, taxExits.size());
        assertEquals("DYNAMIC", taxExits.get(0).getRequestDTO().getMode());
        assertEquals("INV-1", taxExits.get(0).getRequestDTO().getDescription());
        assertEquals("INV-2", taxExits.get(1).getRequestDTO().getDescription());
        Set<String> results = taxExits.stream()
                .map(rs -> rs.getRequestDTO().getResult())
                .collect(Collectors.toSet());
        assertEquals(Set.of("16.0", "8.0"), results);

        assertAsyncThreads();
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void legacyTaxWithoutDynamicConfigUsesTheLibraryErrorIdentity() {
        assertEquals(BigDecimal.ONE, calculator.legacyTax("INV-1"));

        awaitResponses(2);

        FlowWeaverResponse error = responses.stream()
                .filter(rs -> "C_ERR#".equals(rs.getRequestDTO().getCode()))
                .findFirst().orElseThrow();
        assertEquals("ID_ERR#", error.getRequestDTO().getId());
        assertEquals("GC_ERR#", error.getRequestDTO().getGroup());
        assertEquals(StatusEnum.INTERNAL_ERROR, error.getFields().get(PROCESS_STATUS));
    }

    @Test
    void processFailureResolvesExceptionMessageAndFlagsTheSnapshot() {
        InvalidInvoiceException thrown = assertThrows(InvalidInvoiceException.class,
                () -> job.processFailure("BAD-9"));

        awaitResponses(1);

        FlowWeaverResponse failed = byCode(PROCESS_INVOICE_BATCH);
        assertEquals(Phase.EXIT, failed.getRequestDTO().getPhase());
        assertEquals("SOURCE_FAILURE", failed.getRequestDTO().getStatus());
        assertEquals(thrown.getMessage(), failed.getRequestDTO().getResult());
        assertTrue(failed.getMethodSnapshotDTO().isException());
        assertEquals("processFailure", failed.getMethodSnapshotDTO().getMethodName());
    }

    private static InvoiceBatchRequest request(String tenantId) {
        return new InvoiceBatchRequest(
                tenantId,
                List.of(new Invoice("INV-1", new BigDecimal("100.00")),
                        new Invoice("INV-2", new BigDecimal("50.00"))),
                Map.of("campo.conPunto", "valor-punto")
        );
    }
}
