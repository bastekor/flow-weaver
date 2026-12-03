package mx.bastekor.flowweaver.config;

import mx.bastekor.flowweaver.config.properties.FlowWeaverBehaviorProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverRootProperties;
import mx.bastekor.flowweaver.dto.BusinessLogDTO;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.OutputMode;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.handler.LoggingFlowWeaverResultHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.behavior.max-depth=7",
        "flow-weaver.behavior.max-attempts=20",
        "flow-weaver.behavior.print-fallback=false",
        "flow-weaver.frame.output-mode=SINGLE_LINE",
        "flow-weaver.frame.entry-separator=;",
        "flow-weaver.frame.pair-separator=:",
        "flow-weaver.frame.skip-nulls-and-blanks=true",
        "flow-weaver.frame.excluded-keys[0]=host_name",
        "flow-weaver.frame.exclude-data-in-keys[0]=amount",
        "flow-weaver.frame.exclude-data-out-keys[0]=clientId",
        "flow-weaver.frame.exclude-data-in-out-keys[0]=currency",
        "flow-weaver.frame.show-errors=true",
        "flow-weaver.business-logs.EXECUTE-PAYMENT.group=PAYMENTS",
        "flow-weaver.business-logs.EXECUTE-PAYMENT.code=EXECUTE-PAYMENT",
        "flow-weaver.business-logs.EXECUTE-PAYMENT.mode=MERGED",
        "flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].key=clientId",
        "flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].value=request.clientId",
        "flow-weaver.business-logs.EXECUTE-PAYMENT.data-out[0].default-value=Desconocido",
        "flow-weaver.audit-trails.DEBIT-ACCOUNT.group=PAYMENTS",
        "flow-weaver.audit-trails.DEBIT-ACCOUNT.business-log-code=EXECUTE-PAYMENT",
        "flow-weaver.audit-trails.DEBIT-ACCOUNT.code=DEBIT-ACCOUNT",
        "flow-weaver.audit-trails.DEBIT-ACCOUNT.mode=MERGED"
})
class FlowWeaverConfigTest {

    @Autowired
    private FlowWeaverBehaviorProperties behaviorProperties;

    @Autowired
    private FlowWeaverFrameProperties frameProperties;

    @Autowired
    private FlowWeaverRootProperties rootProperties;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void bindsBehaviorPropertiesAndAppliesPostConstructClamp() {
        assertEquals(7, behaviorProperties.getMaxDepth());
        assertEquals(FlowWeaverBehaviorProperties.MAX_ATTEMPTS_LIMIT, behaviorProperties.getMaxAttempts());
        assertFalse(behaviorProperties.isPrintFallback());
    }

    @Test
    void bindsFrameProperties() {
        assertEquals(OutputMode.SINGLE_LINE, frameProperties.getOutputMode());
        assertEquals(";", frameProperties.getEntrySeparator());
        assertEquals(":", frameProperties.getPairSeparator());
        assertTrue(frameProperties.isSkipNullsAndBlanks());
        assertEquals(List.of("host_name"), frameProperties.getExcludedKeys());
        assertEquals(List.of("amount"), frameProperties.getExcludeDataInKeys());
        assertEquals(List.of("clientId"), frameProperties.getExcludeDataOutKeys());
        assertEquals(List.of("currency"), frameProperties.getExcludeDataInOutKeys());
        assertTrue(frameProperties.isShowErrors());
    }

    @Test
    void bindsBusinessAndAuditMaps() {
        assertNotNull(rootProperties.getBusinessLogs());
        assertNotNull(rootProperties.getAuditTrails());

        BusinessLogDTO businessLog = rootProperties.getBusinessLogs().get("EXECUTE-PAYMENT");
        assertNotNull(businessLog);
        assertEquals("PAYMENTS", businessLog.getGroup());
        assertEquals("EXECUTE-PAYMENT", businessLog.getCode());
        assertEquals(Mode.MERGED, businessLog.getMode());
        assertNotNull(businessLog.getDataOut());
        assertEquals("clientId", businessLog.getDataOut()[0].getKey());
        assertEquals("request.clientId", businessLog.getDataOut()[0].getValue());
        assertEquals("Desconocido", businessLog.getDataOut()[0].getDefaultValue());

        assertNotNull(rootProperties.getAuditTrails().get("DEBIT-ACCOUNT"));
        assertEquals("EXECUTE-PAYMENT", rootProperties.getAuditTrails().get("DEBIT-ACCOUNT").getBusinessLogCode());
    }

    @Test
    void registersSingleDefaultResultHandler() {
        assertEquals(1, applicationContext.getBeansOfType(FlowWeaverResultHandler.class).size());
        assertInstanceOf(LoggingFlowWeaverResultHandler.class,
                applicationContext.getBean(FlowWeaverResultHandler.class));
    }
}
