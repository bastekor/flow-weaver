package mx.bastekor.flowweaver.config.properties;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlowWeaverBehaviorPropertiesTest {

    @Test
    void defaultIsThreeAttempts() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();

        config.validate();

        assertEquals(3, config.getMaxAttempts());
    }

    @Test
    void clampsAttemptsAboveLimit() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();
        config.setMaxAttempts(20);

        config.validate();

        assertEquals(FlowWeaverBehaviorProperties.MAX_ATTEMPTS_LIMIT, config.getMaxAttempts());
    }

    @Test
    void treatsZeroAsOneAttempt() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();
        config.setMaxAttempts(0);

        config.validate();

        assertEquals(1, config.getMaxAttempts());
    }

    @Test
    void treatsNegativeAsOneAttempt() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();
        config.setMaxAttempts(-5);

        config.validate();

        assertEquals(1, config.getMaxAttempts());
    }

    @Test
    void acceptsUpperLimitWithoutChange() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();
        config.setMaxAttempts(FlowWeaverBehaviorProperties.MAX_ATTEMPTS_LIMIT);

        config.validate();

        assertEquals(FlowWeaverBehaviorProperties.MAX_ATTEMPTS_LIMIT, config.getMaxAttempts());
    }

    @Test
    void maxDepthDefaultsToThree() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();

        config.validate();

        assertEquals(3, config.getMaxDepth());
    }

    @Test
    void fallbackIsEnabledByDefault() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();

        assertTrue(config.isPrintFallback());
    }

    @Test
    void fallbackCanBeDisabled() {
        FlowWeaverBehaviorProperties config = new FlowWeaverBehaviorProperties();
        config.setPrintFallback(false);

        assertFalse(config.isPrintFallback());
    }
}
