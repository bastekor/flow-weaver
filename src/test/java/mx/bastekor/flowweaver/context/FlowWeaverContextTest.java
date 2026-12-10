package mx.bastekor.flowweaver.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.AUDIT_TRAIL_PREFIX;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.BUSINESS_LOG_PREFIX;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.GROUP_CODE_PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlowWeaverContextTest {

    @AfterEach
    void tearDown() {
        FlowWeaverContext.clearCurrentThreadContainer();
    }

    @Test
    void getCurrentThreadContainer_createsContainer() {
        FlowWeaverContext.clearCurrentThreadContainer();

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
        ThreadContainer container = FlowWeaverContext.getCurrentThreadContainer();

        assertTrue(FlowWeaverContext.peekThreadContainerExists());
        assertSame(container, FlowWeaverContext.getCurrentThreadContainer());
    }

    @Test
    void assignBusinessLogContainer_blankValuesUseGeneratedPrefixes() {
        FlowWeaverContext.clearCurrentThreadContainer();

        BusinessLogContainer container = FlowWeaverContext.assignBusinessLogContainer(" ", " ");

        assertTrue(container.getGroup().startsWith(GROUP_CODE_PREFIX));
        assertTrue(container.getCode().startsWith(BUSINESS_LOG_PREFIX));
    }

    @Test
    void assignBusinessLogContainer_reusesContainerWithSameCode() {
        FlowWeaverContext.clearCurrentThreadContainer();

        BusinessLogContainer first = FlowWeaverContext.assignBusinessLogContainer("GROUP", "CODE");
        BusinessLogContainer second = FlowWeaverContext.assignBusinessLogContainer("OTHER", "CODE");

        assertSame(first, second);
    }

    @Test
    void createAuditTrailContainer_fillsFieldsAndGeneratedCode() {
        BusinessLogContainer parent = new BusinessLogContainer("CORR", "GROUP", "CODE");

        AuditTrailContainer auditTrail = FlowWeaverContext.createAuditTrailContainer(parent, " ");

        assertEquals("GROUP", auditTrail.getGroup());
        assertEquals("CODE", auditTrail.getBusinessLogCode());
        assertEquals("CORR", auditTrail.getCorrelationId());
        assertTrue(auditTrail.getCode().startsWith(AUDIT_TRAIL_PREFIX));
    }

    @Test
    void clearBusinessLogContainer_removesThreadContainerWhenLastIsCleared() {
        FlowWeaverContext.clearCurrentThreadContainer();
        BusinessLogContainer container = FlowWeaverContext.assignBusinessLogContainer("GROUP", "CODE");

        FlowWeaverContext.clearBusinessLogContainer(container.getCode());

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void explicitScope_keepsCorrelationForSequentialSiblingBusinessLogs() {
        FlowWeaverContext.clearCurrentThreadContainer();
        ThreadContainer root = FlowWeaverContext.open("corr-explicit");
        try {
            BusinessLogContainer first = FlowWeaverContext.assignBusinessLogContainer("GROUP", "BL-1");
            FlowWeaverContext.clearBusinessLogContainer(first.getCode());

            assertTrue(FlowWeaverContext.peekThreadContainerExists());
            assertEquals("corr-explicit", FlowWeaverContext.getCurrentThreadContainer().getCorrelationId());

            BusinessLogContainer second = FlowWeaverContext.assignBusinessLogContainer("GROUP", "BL-2");
            assertEquals("corr-explicit", second.getCorrelationId());
            assertSame(root, FlowWeaverContext.getCurrentThreadContainer());
            FlowWeaverContext.clearBusinessLogContainer(second.getCode());

            assertTrue(FlowWeaverContext.peekThreadContainerExists());
            assertEquals("corr-explicit", FlowWeaverContext.getCurrentThreadContainer().getCorrelationId());
        } finally {
            FlowWeaverContext.close();
        }

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void openAdoptsExternalCorrelationId() {
        FlowWeaverContext.clearCurrentThreadContainer();
        ThreadContainer container = FlowWeaverContext.open("external-correlation");

        assertTrue(container.isExplicit());
        assertEquals("external-correlation", container.getCorrelationId());
        assertEquals("external-correlation", FlowWeaverContext.getCurrentThreadContainer().getCorrelationId());

        FlowWeaverContext.close();
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void snapshotAndRunWith_restorePreviousContext() throws Exception {
        FlowWeaverContext.clearCurrentThreadContainer();
        FlowWeaverContext.open("corr-1");
        FlowWeaverContext.Snapshot snapshot = FlowWeaverContext.snapshot();
        FlowWeaverContext.close();

        FlowWeaverContext.open("corr-2");
        try {
            AtomicReference<String> inside = new AtomicReference<>();
            FlowWeaverContext.runWith(snapshot, () ->
                    inside.set(FlowWeaverContext.getCurrentThreadContainer().getCorrelationId()));
            assertEquals("corr-1", inside.get());
            assertEquals("corr-2", FlowWeaverContext.getCurrentThreadContainer().getCorrelationId());
        } finally {
            FlowWeaverContext.close();
        }
    }

    @Test
    void snapshotCanBePropagatedToAnotherThread() throws Exception {
        FlowWeaverContext.clearCurrentThreadContainer();
        FlowWeaverContext.open("corr-thread");
        FlowWeaverContext.Snapshot snapshot = FlowWeaverContext.snapshot();
        FlowWeaverContext.close();

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            String corr = CompletableFuture.supplyAsync(
                    () -> {
                        AtomicReference<String> inside = new AtomicReference<>();
                        FlowWeaverContext.runWith(snapshot, () ->
                                inside.set(FlowWeaverContext.getCurrentThreadContainer().getCorrelationId()));
                        return inside.get();
                    },
                    executor
            ).get(5, TimeUnit.SECONDS);
            assertEquals("corr-thread", corr);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void lazyBehaviorStillCreatesNewCorrelationAfterLastBusinessLog() {
        FlowWeaverContext.clearCurrentThreadContainer();
        BusinessLogContainer first = FlowWeaverContext.assignBusinessLogContainer("GROUP", "BL-1");
        String firstCorr = first.getCorrelationId();
        FlowWeaverContext.clearBusinessLogContainer(first.getCode());

        BusinessLogContainer second = FlowWeaverContext.assignBusinessLogContainer("GROUP", "BL-2");
        assertNotNull(second.getCorrelationId());
        assertNotEquals(firstCorr, second.getCorrelationId());
    }
}
