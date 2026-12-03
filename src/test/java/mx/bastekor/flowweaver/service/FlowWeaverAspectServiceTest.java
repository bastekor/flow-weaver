package mx.bastekor.flowweaver.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.ToString;
import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.config.properties.FlowWeaverBehaviorProperties;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.dto.AuditTrailDTO;
import mx.bastekor.flowweaver.dto.BusinessLogDTO;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.mapper.RequestDTOMapper;
import mx.bastekor.flowweaver.mapper.SafeSnapshotMapper;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.util.FrameExtractor;
import mx.bastekor.flowweaver.util.FrameFormatter;
import mx.bastekor.flowweaver.util.SafeSerializer;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.INTERCEPTED_THREAD_NAME;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.MAPPED_DURATION;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.METHOD_DURATION;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.ORIGIN_THREAD_NAME;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.PROCESS_STATUS;
import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.StatusEnum.EXTERNAL_ERROR;
import static mx.bastekor.flowweaver.enums.StatusEnum.EXTERNAL_FAILURE;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_SUCCESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlowWeaverAspectServiceTest {

    private static final String MC = json("/snapshots/method-contract.jsonc");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @Mock
    private Environment environment;
    @Mock
    private FrameExtractor frameExtractor;
    @Mock
    private FrameFormatter frameFormatter;
    @Mock
    private RequestDTOMapper requestDTOMapper;
    @Mock
    private FlowWeaverBehaviorProperties behaviorProperties;
    @Mock
    private FlowWeaverFrameProperties frameProperties;
    @Mock
    private FlowWeaverResultHandler flowWeaverResultHandler;

    @InjectMocks
    private FlowWeaverAspectService flowWeaverAspectService;

    @BeforeEach
    void setup() {
        when(behaviorProperties.getMaxDepth()).thenReturn(5);
        when(behaviorProperties.getMaxAttempts()).thenReturn(3);
        when(frameExtractor.extract(any(), anyInt())).thenReturn(new LinkedHashMap<>());
    }

    private static String json(String resource) {
        try {
            var is = Objects.requireNonNull(
                    FlowWeaverAspectServiceTest.class.getResourceAsStream(resource),
                    "Resource not found: " + resource);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("Failed to read " + resource, e);
        }
    }

    @Test
    void test() throws Exception {

        Method method = PaymentComponent.class.getMethod("paymentByDebitCard", String.class, double.class, String.class, String.class);
        BusinessLog businessLog = this.getBusinessLogAnnotation(method);
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(methodSignature.getMethod()).thenReturn(method);
        when(joinPoint.getArgs()).thenReturn(new Object[]{"Paguitos NU", 150.0, "5234123443219876", "55443456789988987654"});

        String uuid = UUID.randomUUID().toString();
        when(requestDTOMapper.resolveBusinessLog(any(BusinessLogContainer.class)))
                .thenAnswer(invocation -> new BusinessLogDTO());
        when(requestDTOMapper.build(any(BusinessLogContainer.class), any(BusinessLogDTO.class)))
                .thenAnswer(invocation -> {
                    RequestDTO dto = new RequestDTO();
                    dto.setId(uuid);
                    dto.setGroup("GROUP");
                    dto.setCode("MX-002");
                    dto.setDescription("Pago con tarjeta de debito");
                    dto.setStatus(StatusEnum.SOURCE_SUCCESS.name());
                    dto.setResult("en MXN");
                    dto.setMode("STATIC");
                    dto.setPhase(Phase.EXIT);
                    return dto;
                });

        Person person = new Person("Juan", "juan@test.com", new Money("MXN", java.math.BigDecimal.valueOf(200)));
        String request = SafeSnapshotMapper.mapArgs(joinPoint, 5);
        String response = SafeSnapshotMapper.mapObject(person, 3);
        BusinessLogContainer businessLogContainer = new BusinessLogContainer(uuid, "GROUP", "CODE");
        businessLogContainer.setBusinessLog(businessLog);
        businessLogContainer.setStatus(StatusEnum.SOURCE_SUCCESS);
        businessLogContainer.setExitSignature(request);
        businessLogContainer.setResponse(response);

        flowWeaverAspectService.processBusinessLog(businessLogContainer);
    }

    @Test
    void printsFallbackWhenEnabledAndHandlerFailsWithoutRecovery() {
        stubUnrecoverableHandler();

        when(behaviorProperties.isPrintFallback()).thenReturn(true);
        when(frameFormatter.format(any(), any())).thenReturn("frame");

        BusinessLogContainer container = new BusinessLogContainer("ID", "GROUP", "CODE");
        container.setExitSignature("{}");
        container.setResponse("{}");
        flowWeaverAspectService.processBusinessLog(container);

        verify(frameFormatter, times(1)).format(any(), any());
    }

    @Test
    void doesNotPrintFallbackWhenDisabledAndHandlerFailsWithoutRecovery() {
        stubUnrecoverableHandler();

        when(behaviorProperties.isPrintFallback()).thenReturn(false);

        BusinessLogContainer container = new BusinessLogContainer("ID", "GROUP", "CODE");
        container.setExitSignature("{}");
        container.setResponse("{}");
        flowWeaverAspectService.processBusinessLog(container);

        verify(frameFormatter, never()).format(any(), any());
    }

    @Test
    void retriesRecoverableFailureUntilSuccess() {
        stubRecoverableHandler();
        doThrow(new FlowWeaverException("reintentable", EXTERNAL_FAILURE, true))
                .doNothing()
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        verify(flowWeaverResultHandler, times(2)).handle(any());
        verify(frameFormatter, never()).format(any(), any());
    }

    @Test
    void stopsAfterMaxAttemptsAndPrintsFallbackWithFixedProperties() {
        when(behaviorProperties.getMaxAttempts()).thenReturn(2);
        when(behaviorProperties.isPrintFallback()).thenReturn(true);
        when(frameFormatter.format(any(), any())).thenReturn("frame");
        stubRecoverableHandler();
        doThrow(new FlowWeaverException("reintentable", EXTERNAL_FAILURE, true))
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        verify(flowWeaverResultHandler, times(2)).handle(any());
        ArgumentCaptor<FlowWeaverFrameProperties> propertiesCaptor = ArgumentCaptor.forClass(FlowWeaverFrameProperties.class);
        verify(frameFormatter, times(1)).format(any(), propertiesCaptor.capture());
        FlowWeaverFrameProperties used = propertiesCaptor.getValue();
        assertTrue(used.isShowErrors());
        assertEquals(DUAL_LINE, used.getOutputMode());
        assertEquals("|", used.getEntrySeparator());
        assertEquals("=", used.getPairSeparator());
        assertNotSame(frameProperties, used);
    }

    @Test
    void recordsProcessStatusForUnrecoverableFailure() {
        stubUnrecoverableHandler();

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        assertEquals(EXTERNAL_FAILURE, responseCaptor.getValue().getFields().get(PROCESS_STATUS));
    }

    @Test
    void retriesInternalErrorCausedByConflictingSeparatorsWithoutFallback() {
        stubRecoverableHandler();
        doThrow(new FlowWeaverException("entrySeparator ('|') no válido", INTERNAL_ERROR, true))
                .doNothing()
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        verify(flowWeaverResultHandler, times(2)).handle(any());
        verify(frameFormatter, never()).format(any(), any());
        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler, times(2)).handle(responseCaptor.capture());
        assertEquals(INTERNAL_SUCCESS, responseCaptor.getValue().getFields().get(PROCESS_STATUS));
    }

    @Test
    void internalErrorRecoverableWithoutSeparatorStopsAndPrintsFallback() {
        when(behaviorProperties.isPrintFallback()).thenReturn(true);
        when(frameFormatter.format(any(), any())).thenReturn("frame");
        stubRecoverableHandler();
        doThrow(new FlowWeaverException("fallo interno", INTERNAL_ERROR, true))
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        verify(flowWeaverResultHandler, times(1)).handle(any());
        verify(frameFormatter, times(1)).format(any(), any());
        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        assertEquals(INTERNAL_ERROR, responseCaptor.getValue().getFields().get(PROCESS_STATUS));
    }

    @Test
    void internalErrorNotRecoverableStopsAndPrintsFallback() {
        when(behaviorProperties.isPrintFallback()).thenReturn(true);
        when(frameFormatter.format(any(), any())).thenReturn("frame");
        stubRecoverableHandler();
        doThrow(new FlowWeaverException("fallo interno", INTERNAL_ERROR))
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        verify(flowWeaverResultHandler, times(1)).handle(any());
        verify(frameFormatter, times(1)).format(any(), any());
        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        assertEquals(INTERNAL_ERROR, responseCaptor.getValue().getFields().get(PROCESS_STATUS));
    }

    @Test
    void unknownExceptionSetsExternalErrorAndPrintsFallback() {
        when(behaviorProperties.isPrintFallback()).thenReturn(false);
        stubRecoverableHandler();
        doThrow(new IllegalStateException("boom"))
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        verify(flowWeaverResultHandler, times(1)).handle(any());
        verify(frameFormatter, never()).format(any(), any());
        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        assertEquals(EXTERNAL_ERROR, responseCaptor.getValue().getFields().get(PROCESS_STATUS));
    }

    @Test
    void handlerReceivesDerivedFieldsAlreadyResolved() {
        stubRecoverableHandler();
        BusinessLogContainer container = businessLogContainer();
        container.setOriginThreadName("origin-thread");
        container.setInterceptedThreadName("intercepted-thread");

        flowWeaverAspectService.processBusinessLog(container);

        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        Map<String, Object> fields = responseCaptor.getValue().getFields();
        assertTrue(fields.containsKey(METHOD_DURATION));
        assertTrue(fields.containsKey(MAPPED_DURATION));
        assertEquals("origin-thread", fields.get(ORIGIN_THREAD_NAME));
        assertEquals("intercepted-thread", fields.get(INTERCEPTED_THREAD_NAME));
    }

    @Test
    void processAuditTrail_fillsResponseAndCallsHandler() {
        AuditTrailContainer container = new AuditTrailContainer();
        container.setGroup("GROUP");
        container.setBusinessLogCode("PARENT");
        container.setCode("AT");
        container.setCorrelationId("ID");
        container.setEntrySignature("{}");
        container.setStatus(StatusEnum.SOURCE_SUCCESS);
        when(requestDTOMapper.resolveAuditTrail(any(AuditTrailContainer.class)))
                .thenAnswer(invocation -> new AuditTrailDTO());
        when(requestDTOMapper.build(any(AuditTrailContainer.class), any(AuditTrailDTO.class)))
                .thenAnswer(invocation -> {
                    RequestDTO dto = new RequestDTO();
                    dto.setId("ID");
                    dto.setGroup("GROUP");
                    dto.setCode("AT");
                    dto.setResolutions(Map.of());
                    return dto;
                });

        flowWeaverAspectService.processAuditTrail(container);

        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        assertEquals(INTERNAL_SUCCESS, responseCaptor.getValue().getFields().get(PROCESS_STATUS));
        assertEquals(container.getDuration(), responseCaptor.getValue().getMethodSnapshotDTO().getMethodDuration());
    }

    @Test
    void unresolvedAnnotation_usesDefaultRequestDTOAndInternalError() {
        when(requestDTOMapper.resolveBusinessLog(any(BusinessLogContainer.class))).thenReturn(null);
        when(requestDTOMapper.defaultRequestDTO()).thenAnswer(invocation -> mapperDefaultRequestDTO());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        FlowWeaverResponse response = responseCaptor.getValue();
        assertEquals(INTERNAL_ERROR, response.getFields().get(PROCESS_STATUS));
        assertEquals("ID_ERR#", response.getRequestDTO().getId());
    }

    @Test
    void externalErrorRecoverable_retriesThenStopsWithoutFallback() {
        stubRecoverableHandler();
        doThrow(new FlowWeaverException("reintentable", EXTERNAL_ERROR, true))
                .doNothing()
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        verify(flowWeaverResultHandler, times(2)).handle(any());
        verify(frameFormatter, never()).format(any(), any());
    }

    @Test
    void exceptionWithNullStatusAndMessage_isHandledWithoutThrowing() {
        stubRecoverableHandler();
        doThrow(new FlowWeaverException(null, null))
                .when(flowWeaverResultHandler).handle(any());

        flowWeaverAspectService.processBusinessLog(businessLogContainer());

        ArgumentCaptor<FlowWeaverResponse> responseCaptor = ArgumentCaptor.forClass(FlowWeaverResponse.class);
        verify(flowWeaverResultHandler).handle(responseCaptor.capture());
        assertNull(responseCaptor.getValue().getFields().get(PROCESS_STATUS));
    }

    private static RequestDTO mapperDefaultRequestDTO() {
        RequestDTO dto = new RequestDTO();
        dto.setId("ID_ERR#");
        dto.setGroup("GC_ERR#");
        dto.setCode("C_ERR#");
        return dto;
    }

    private static BusinessLogContainer businessLogContainer() {
        BusinessLogContainer container = new BusinessLogContainer("ID", "GROUP", "CODE");
        container.setExitSignature("{}");
        container.setResponse("{}");
        return container;
    }

    private void stubRecoverableHandler() {
        when(requestDTOMapper.resolveBusinessLog(any(BusinessLogContainer.class)))
                .thenAnswer(invocation -> new BusinessLogDTO());
        when(requestDTOMapper.build(any(BusinessLogContainer.class), any(BusinessLogDTO.class)))
                .thenAnswer(invocation -> {
                    RequestDTO dto = new RequestDTO();
                    dto.setId("ID");
                    dto.setGroup("GROUP");
                    dto.setCode("CODE");
                    dto.setResolutions(Map.of());
                    return dto;
                });
    }

    private void stubUnrecoverableHandler() {
        when(requestDTOMapper.resolveBusinessLog(any(BusinessLogContainer.class)))
                .thenAnswer(invocation -> new BusinessLogDTO());
        when(requestDTOMapper.build(any(BusinessLogContainer.class), any(BusinessLogDTO.class)))
                .thenAnswer(invocation -> {
                    RequestDTO dto = new RequestDTO();
                    dto.setId("ID");
                    dto.setGroup("GROUP");
                    dto.setCode("CODE");
                    dto.setResolutions(Map.of());
                    return dto;
                });
        doThrow(new FlowWeaverException("fallo", StatusEnum.EXTERNAL_FAILURE))
                .when(flowWeaverResultHandler).handle(any());
    }

    private static String buildSnapshot(int maxDepth, Object arg0) throws Exception {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("args0", SafeSerializer.rawValue(arg0, 0, maxDepth));
        return MAPPER.writeValueAsString(root);
    }

    private BusinessLog getBusinessLogAnnotation(Method method) {
        return method.getAnnotation(BusinessLog.class);
    }

    static class PaymentComponent {

        @BusinessLog(
                code = "MX-002",
                description = "arg[0]",
                defaultDescription = "Pago con tarjeta de debito",
                value = "amount",
                defaultValue = "en MXN",
                exception = "exception.message",
                defaultException = "Error en el pago con tdd",
                dataOut = {
                        @DataParam(key = "accountNumber", value = "accountNumber", defaultValue = "0"),
                        @DataParam(key = "cardNumber", value = "cardNumber", defaultValue = "0")
                }
        )
        public boolean paymentByDebitCard(String description, double amount, String accountNumber, String cardNumber) {
            return true;
        }
    }

    @Getter
    @ToString
    @AllArgsConstructor
    static class Person {
        private String name;
        private String email;
        private Money amount;
    }

    @Getter
    @ToString
    @AllArgsConstructor
    static class Money {
        private String currency;
        private BigDecimal amount;
    }

    @Getter
    @AllArgsConstructor
    static class CustomEx extends RuntimeException {
        private String errorCode;

        public CustomEx(String message, String errorCode) {
            super(message);
            this.errorCode = errorCode;
        }
    }
}