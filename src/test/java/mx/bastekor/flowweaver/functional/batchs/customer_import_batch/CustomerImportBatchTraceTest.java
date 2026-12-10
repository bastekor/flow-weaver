package mx.bastekor.flowweaver.functional.batchs.customer_import_batch;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.job.CustomerImportBatch;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.CustomerRow;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.ImportRequest;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto.ImportResponse;
import mx.bastekor.flowweaver.functional.batchs.customer_import_batch.processor.CustomerNormalizer;
import mx.bastekor.flowweaver.functional.support.AbstractTraceTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.CHECK_DUPLICATE;
import static mx.bastekor.flowweaver.functional.batchs.customer_import_batch.constant.CustomerImportConstants.IMPORT_CUSTOMERS;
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
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.group=IMPORT-CONFIG",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.code=IMPORT-CUSTOMERS",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.mode=MERGED",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[0].key=source",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[0].value=request.source",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[0].default-value=SIN-FUENTE",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[1].key=lastEmail",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[1].value=request.rows[-1].email",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[1].default-value=SIN-CORREO",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[2].key=dottedKey",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[2].value=request.metadata[\"campo.conPunto\"]",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[2].default-value=SIN-METADATO",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[3].key=missing",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[3].value=request.noExiste",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[3].default-value=NO-RESUELTO",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[4].key=origin",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[4].value=request.source",
        "flow-weaver.business-logs.IMPORT-CUSTOMERS.data-in-out[4].default-value=ORIGEN-DESCONOCIDO",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.group=IMPORT-CONFIG",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.business-log-code=IMPORT-CUSTOMERS",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.code=CHECK-DUPLICATE",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.mode=DYNAMIC",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.description=args[0].email",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.default-description=Cliente sin correo",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.value=response",
        "flow-weaver.audit-trails.CHECK-DUPLICATE.default-value=NO-UNICO"
})
class CustomerImportBatchTraceTest extends AbstractTraceTest {

    @Autowired
    private CustomerImportBatch job;

    @Autowired
    private CustomerNormalizer normalizer;

    @Test
    void importCustomersResolvesExpressionsFallbacksAndMergedConfig() {
        ImportResponse response = job.importCustomers(request("CSV"));

        awaitResponses(15);

        RequestDTO root = byCode(IMPORT_CUSTOMERS).getRequestDTO();
        assertEquals(Phase.EXIT, root.getPhase());
        assertEquals("SOURCE_SUCCESS", root.getStatus());
        assertEquals("MERGED", root.getMode());
        assertEquals("IMPORT-CONFIG", root.getGroup());
        assertEquals("CSV", root.getDescription());
        assertEquals(String.valueOf(response.getImported()), root.getResult());

        Map<String, String> data = root.getData().getDataInOut();
        assertEquals("CSV", data.get("source"));
        assertEquals("beto@test.com", data.get("lastEmail"));
        assertEquals("valor-punto", data.get("dottedKey"));
        assertEquals("NO-RESUELTO", data.get("missing"));
        assertEquals("CSV", data.get("origin"));

        assertTrue(root.getResolutions().get("data_in_out_missing").isFallback());
        assertNotNull(root.getResolutions().get("data_in_out_missing").getError());
        assertFalse(root.getResolutions().get("data_in_out_source").isFallback());
        assertEquals("NO-RESUELTO", byCode(IMPORT_CUSTOMERS).getFields().get("data_in_out_missing"));
        assertEquals(StatusEnum.INTERNAL_SUCCESS,
                byCode(IMPORT_CUSTOMERS).getFields().get(PROCESS_STATUS));

        List<FlowWeaverResponse> duplicates = byCodeAll(CHECK_DUPLICATE);
        assertEquals(4, duplicates.size());
        List<FlowWeaverResponse> exits = duplicates.stream()
                .filter(rs -> rs.getRequestDTO().getPhase() == Phase.EXIT)
                .toList();
        assertEquals(2, exits.size());
        assertEquals("DYNAMIC", exits.get(0).getRequestDTO().getMode());
        Set<String> descriptions = exits.stream()
                .map(rs -> rs.getRequestDTO().getDescription())
                .collect(Collectors.toSet());
        assertEquals(Set.of("ana@test.com", "beto@test.com"), descriptions);

        assertAsyncThreads();
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void legacyNormalizeWithoutDynamicConfigUsesTheLibraryErrorIdentity() {
        assertEquals("ana", normalizer.legacyNormalize("ANA"));

        awaitResponses(2);

        FlowWeaverResponse error = responses.stream()
                .filter(rs -> "C_ERR#".equals(rs.getRequestDTO().getCode()))
                .findFirst().orElseThrow();
        assertEquals("ID_ERR#", error.getRequestDTO().getId());
        assertEquals("GC_ERR#", error.getRequestDTO().getGroup());
        assertEquals(StatusEnum.INTERNAL_ERROR, error.getFields().get(PROCESS_STATUS));
    }

    @Test
    void importFailureResolvesExceptionMessageAndFlagsTheSnapshot() {
        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> job.importFailure("CSV-NA"));

        awaitResponses(1);

        FlowWeaverResponse failed = byCode(IMPORT_CUSTOMERS);
        assertEquals(Phase.EXIT, failed.getRequestDTO().getPhase());
        assertEquals("SOURCE_FAILURE", failed.getRequestDTO().getStatus());
        assertEquals(thrown.getMessage(), failed.getRequestDTO().getResult());
        assertTrue(failed.getMethodSnapshotDTO().isException());
        assertEquals("importFailure", failed.getMethodSnapshotDTO().getMethodName());
    }

    private static ImportRequest request(String source) {
        return new ImportRequest(
                source,
                List.of(new CustomerRow(1, "Ana", "ana@test.com"),
                        new CustomerRow(2, "Beto", "beto@test.com")),
                Map.of("campo.conPunto", "valor-punto")
        );
    }
}
