package mx.bastekor.flowweaver.exception;

import org.junit.jupiter.api.Test;

import static mx.bastekor.flowweaver.enums.StatusEnum.EXTERNAL_ERROR;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlowWeaverExceptionTest {

    @Test
    void twoArgumentConstructorCreatesNonRecoverableException() {
        FlowWeaverException exception = new FlowWeaverException("fallo", EXTERNAL_ERROR);

        assertEquals("fallo", exception.getMessage());
        assertEquals(EXTERNAL_ERROR, exception.getStatus());
        assertFalse(exception.isRecoverable());
    }

    @Test
    void threeArgumentConstructorPreservesRecoverableFlag() {
        FlowWeaverException exception = new FlowWeaverException("reintentar", INTERNAL_ERROR, true);

        assertEquals("reintentar", exception.getMessage());
        assertEquals(INTERNAL_ERROR, exception.getStatus());
        assertTrue(exception.isRecoverable());
    }

    @Test
    void causeConstructorKeepsCauseAndIsNotRecoverable() {
        RuntimeException cause = new RuntimeException("origen");

        FlowWeaverException exception = new FlowWeaverException("fallo", EXTERNAL_ERROR, cause);

        assertEquals("fallo", exception.getMessage());
        assertSame(cause, exception.getCause());
        assertEquals(EXTERNAL_ERROR, exception.getStatus());
        assertFalse(exception.isRecoverable());
    }
}
