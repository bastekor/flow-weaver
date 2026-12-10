package mx.bastekor.flowweaver.functional.libraries.idempotency_cache;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheRequest;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto.CacheResult;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.exception.CacheBackendException;
import mx.bastekor.flowweaver.functional.libraries.idempotency_cache.service.IdempotencyCacheTemplate;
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

import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.COMPUTE_KEY;
import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.GROUP;
import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.IDEMPOTENT_OPERATION;
import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.LOOKUP_CACHE;
import static mx.bastekor.flowweaver.functional.libraries.idempotency_cache.constant.IdempotencyConstants.STORE_CACHE;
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
class IdempotencyCacheFlowTest {

    @MockBean
    private IFlowWeaverAspectService aspectService;

    @Autowired
    private IdempotencyCacheTemplate template;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        Mockito.reset(aspectService);
    }

    @Test
    void missPublishesOneRootAndTwoEventsPerCacheStep() {
        CacheResult result = template.getOrCompute(request("REQ", "payload"));

        assertNotNull(result);
        assertTrue(result.isHit());
        assertEquals("payload", result.getValue());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(6)).processAuditTrail(atCaptor.capture());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(IDEMPOTENT_OPERATION, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(Mode.MERGED, root.getBusinessLog().mode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertTrue(root.getExitSignature().contains("_fields"));
        assertTrue(root.getResponse().contains("hit"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        Map<String, Long> counts = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(Set.of(COMPUTE_KEY, LOOKUP_CACHE, STORE_CACHE), counts.keySet());
        counts.forEach((code, count) -> assertEquals(2L, count, code));

        audits.forEach(audit -> {
            assertEquals(root.getCorrelationId(), audit.getCorrelationId());
            assertEquals(IDEMPOTENT_OPERATION, audit.getBusinessLogCode());
            assertEquals(GROUP, audit.getGroup());
            assertEquals(StatusEnum.SOURCE_SUCCESS, audit.getStatus());
        });

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void hitSkipsTheStoreStepButStillAuditsLookup() {
        CacheResult result = template.getOrCompute(request("cached", "payload"));

        assertTrue(result.isHit());
        assertEquals("VALOR-cached-7", result.getValue());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(4)).processAuditTrail(atCaptor.capture());

        assertEquals(StatusEnum.SOURCE_SUCCESS, blCaptor.getValue().getStatus());
        Map<String, Long> counts = atCaptor.getAllValues().stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(2L, counts.get(COMPUTE_KEY));
        assertEquals(2L, counts.get(LOOKUP_CACHE));
        assertFalse(counts.containsKey(STORE_CACHE));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void backendFailurePropagatesAndStopsBeforeStoring() {
        CacheBackendException thrown = assertThrows(CacheBackendException.class,
                () -> template.getOrCompute(request("backend-down", "payload")));

        assertEquals("Backend de caché no disponible", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(4)).processAuditTrail(atCaptor.capture());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Backend de caché"));

        Map<String, Long> counts = atCaptor.getAllValues().stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(2L, counts.get(COMPUTE_KEY));
        assertEquals(2L, counts.get(LOOKUP_CACHE));
        assertFalse(counts.containsKey(STORE_CACHE));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    private static CacheRequest request(String prefix, String payload) {
        return new CacheRequest(prefix, payload, Map.of("campo.conPunto", "valor-punto"));
    }
}
