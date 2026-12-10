package mx.bastekor.flowweaver.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.AUDIT_TRAIL_PREFIX;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.BUSINESS_LOG_PREFIX;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.GROUP_CODE_PREFIX;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        assertEquals("CODE", auditTrail.getParentCode());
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
}
