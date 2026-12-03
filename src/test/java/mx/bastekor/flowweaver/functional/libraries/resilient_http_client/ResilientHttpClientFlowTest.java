package mx.bastekor.flowweaver.functional.libraries.resilient_http_client;

import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.context.FlowWeaverContext;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpRequestSpec;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto.HttpResult;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.exception.RemoteCallException;
import mx.bastekor.flowweaver.functional.libraries.resilient_http_client.service.ResilientHttpClient;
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

import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.BUILD_REQUEST;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.EXECUTE_REQUEST;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.GROUP;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.HTTP_CALL;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.HTTP_HEALTH;
import static mx.bastekor.flowweaver.functional.libraries.resilient_http_client.constant.HttpClientConstants.PARSE_RESPONSE;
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
class ResilientHttpClientFlowTest {

    @MockBean
    private IFlowWeaverAspectService aspectService;

    @Autowired
    private ResilientHttpClient client;

    @BeforeEach
    void setUp() {
        FlowWeaverContext.clearCurrentThreadContainer();
        Mockito.reset(aspectService);
    }

    @Test
    void callPublishesOneRootAndTwoEventsPerClientStep() {
        HttpResult result = client.call(spec("/api/resource"));

        assertNotNull(result);
        assertEquals(200, result.getStatus());
        assertEquals("RAW-OK", result.getBody());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(6)).processAuditTrail(atCaptor.capture());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(HTTP_CALL, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(Mode.MERGED, root.getBusinessLog().mode());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertTrue(root.getExitSignature().contains("_fields"));
        assertTrue(root.getResponse().contains("status"));

        List<AuditTrailContainer> audits = atCaptor.getAllValues();
        Map<String, Long> counts = audits.stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(Set.of(BUILD_REQUEST, EXECUTE_REQUEST, PARSE_RESPONSE), counts.keySet());
        counts.forEach((code, count) -> assertEquals(2L, count, code));

        audits.forEach(audit -> {
            assertEquals(root.getCorrelationId(), audit.getCorrelationId());
            assertEquals(HTTP_CALL, audit.getBusinessLogCode());
            assertEquals(GROUP, audit.getGroup());
            assertEquals(StatusEnum.SOURCE_SUCCESS, audit.getStatus());
        });

        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void healthPublishesOnlyTheRootAndClearsTheContext() {
        assertEquals("UP", client.health());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(0)).processAuditTrail(Mockito.any());

        BusinessLogContainer root = blCaptor.getValue();
        assertEquals(HTTP_HEALTH, root.getCode());
        assertEquals(GROUP, root.getGroup());
        assertEquals(StatusEnum.SOURCE_SUCCESS, root.getStatus());
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    @Test
    void remoteFailurePropagatesAndStopsBeforeParsing() {
        RemoteCallException thrown = assertThrows(RemoteCallException.class,
                () -> client.call(spec("/fail")));

        assertEquals("Servidor remoto caído", thrown.getMessage());

        ArgumentCaptor<BusinessLogContainer> blCaptor = ArgumentCaptor.forClass(BusinessLogContainer.class);
        ArgumentCaptor<AuditTrailContainer> atCaptor = ArgumentCaptor.forClass(AuditTrailContainer.class);
        verify(aspectService, times(1)).processBusinessLog(blCaptor.capture());
        verify(aspectService, times(4)).processAuditTrail(atCaptor.capture());

        assertEquals(StatusEnum.SOURCE_FAILURE, blCaptor.getValue().getStatus());
        assertTrue(blCaptor.getValue().getResponse().contains("Servidor remoto caído"));

        Map<String, Long> counts = atCaptor.getAllValues().stream()
                .collect(Collectors.groupingBy(AuditTrailContainer::getCode, Collectors.counting()));
        assertEquals(2L, counts.get(BUILD_REQUEST));
        assertEquals(2L, counts.get(EXECUTE_REQUEST));
        assertFalse(counts.containsKey(PARSE_RESPONSE));
        assertFalse(FlowWeaverContext.peekThreadContainerExists());
    }

    private static HttpRequestSpec spec(String path) {
        return new HttpRequestSpec("https://api.test" + path, "GET",
                Map.of("campo.conPunto", "valor-punto"));
    }
}
