package mx.bastekor.flowweaver.handler;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.OutputMode;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import mx.bastekor.flowweaver.util.FlowWeaverTemplateResolver;
import mx.bastekor.flowweaver.util.FrameFormatter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.MAPPED_DURATION;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.METHOD_DURATION;
import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoggingFlowWeaverResultHandlerTest {

    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(LoggingFlowWeaverResultHandler.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void resetsFramePropertiesWhenSeparatorsCollide() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(OutputMode.SINGLE_LINE);
        properties.setEntrySeparator("|");
        properties.setPairSeparator("|");
        FlowWeaverTemplateResolver resolver = mock(FlowWeaverTemplateResolver.class);
        when(resolver.resolve(anyString(), anyMap(), any(), same(properties)))
                .thenThrow(new FlowWeaverException("entrySeparator ('|') and pairSeparator ('|') must differ", INTERNAL_ERROR, true));
        LoggingFlowWeaverResultHandler handler = new LoggingFlowWeaverResultHandler(properties, resolver);

        assertThrows(FlowWeaverException.class, () -> handler.handle(response(Map.of())));

        assertEquals(DUAL_LINE, properties.getOutputMode());
        assertEquals("|", properties.getEntrySeparator());
        assertEquals("=", properties.getPairSeparator());
    }

    @Test
    void passesThroughFieldsAndResolutionsToResolver() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        FlowWeaverTemplateResolver resolver = mock(FlowWeaverTemplateResolver.class);
        when(resolver.resolve(anyString(), anyMap(), any(), same(properties))).thenReturn(List.of("frame"));
        LoggingFlowWeaverResultHandler handler = new LoggingFlowWeaverResultHandler(properties, resolver);
        FlowWeaverResponse response = response(Map.of());
        Map<String, Object> fields = new HashMap<>();
        fields.put(METHOD_DURATION, "10ms");
        fields.put(MAPPED_DURATION, "5ms");
        response.setFields(fields);

        handler.handle(response);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> fieldsCaptor = ArgumentCaptor.forClass(Map.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, ResolutionResult>> resolutionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(resolver).resolve(eq("ID|GROUP|CODE"), fieldsCaptor.capture(), resolutionsCaptor.capture(), same(properties));
        assertEquals("10ms", fieldsCaptor.getValue().get(METHOD_DURATION));
        assertEquals("5ms", fieldsCaptor.getValue().get(MAPPED_DURATION));
        assertEquals(Map.of(), resolutionsCaptor.getValue());
    }

    @Test
    void logsOneEventPerResolvedLine() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setShowErrors(true);
        FlowWeaverTemplateResolver resolver = mock(FlowWeaverTemplateResolver.class);
        Map<String, ResolutionResult> resolutions = Map.of(
                "amount", new ResolutionResult(null, null, null, null, null, true, null, null,
                        new ResolutionError("no se pudo resolver", List.of("revisar request"))));
        when(resolver.resolve(anyString(), anyMap(), same(resolutions), same(properties)))
                .thenReturn(List.of("result line", "error line 1", "error line 2"));
        LoggingFlowWeaverResultHandler handler = new LoggingFlowWeaverResultHandler(properties, resolver);

        handler.handle(response(resolutions));

        assertEquals(List.of("result line", "error line 1", "error line 2"), loggedMessages());
    }

    @Test
    void logsOneEventPerRealLogFmtLine() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(OutputMode.LOG_FMT);
        properties.setShowErrors(true);
        LoggingFlowWeaverResultHandler handler =
                new LoggingFlowWeaverResultHandler(properties, new FlowWeaverTemplateResolver(new FrameFormatter()));
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("amount", resolution("no se pudo resolver", List.of("revisar request")));
        resolutions.put("clientId", resolution("cliente inválido", List.of()));
        FlowWeaverResponse response = response(resolutions);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("fw_request_id", "abc-123");
        response.setFields(fields);

        handler.handle(response);

        assertEquals(List.of(
                "msg=\"flow-weaver result\" fw_request_id=abc-123",
                "msg=\"flow-weaver error\" key=amount message=\"no se pudo resolver\" suggestion_0=\"revisar request\"",
                "msg=\"flow-weaver error\" key=clientId message=\"cliente inválido\""), loggedMessages());
        assertTrue(loggedMessages().stream().noneMatch(message -> message.contains("\n")));
    }

    @Test
    void logsOnlyTheResultLineForRealLogFmtWithoutErrors() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(OutputMode.LOG_FMT);
        properties.setShowErrors(true);
        LoggingFlowWeaverResultHandler handler =
                new LoggingFlowWeaverResultHandler(properties, new FlowWeaverTemplateResolver(new FrameFormatter()));
        FlowWeaverResponse response = response(Map.of());
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("fw_request_id", "abc-123");
        response.setFields(fields);

        handler.handle(response);

        assertEquals(List.of("msg=\"flow-weaver result\" fw_request_id=abc-123"), loggedMessages());
    }

    @Test
    void logsOneErrorDiagBannerIncludingItsNewLines() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(OutputMode.ERROR_DIAG);
        properties.setShowErrors(true);
        LoggingFlowWeaverResultHandler handler =
                new LoggingFlowWeaverResultHandler(properties, new FlowWeaverTemplateResolver(new FrameFormatter()));
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("amount", new ResolutionResult(
                "{\"_fields\":{}}", "_fields", "amount", "amount",
                null, true, "1ms", "amount", new ResolutionError("no se pudo resolver", List.of("revisar"))));
        FlowWeaverResponse response = response(resolutions);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("fw_request_id", "abc-123");
        response.setFields(fields);

        handler.handle(response);

        List<String> messages = loggedMessages();
        assertEquals(1, messages.size());
        String banner = messages.get(0);
        assertTrue(banner.startsWith("\n" + "#".repeat(50) + "\n"));
        assertTrue(banner.contains(" - Flow Weaver Result(ID|GROUP|CODE) [1]"));
        assertTrue(banner.contains("msg=\"flow-weaver result\" fw_request_id=abc-123"));
        assertTrue(banner.contains(" - Flow Weaver Errors(ID|GROUP|CODE) [1]"));
        assertTrue(banner.contains("snapshot(jsonReq): {\"_fields\":{}}"));
        assertTrue(banner.contains("\t * [1] key=amount, fieldState=ABSENT\n"));
        assertTrue(banner.contains("\t\t # - error.message=\"no se pudo resolver\""));
    }

    private static ResolutionResult resolution(String message, List<String> suggestions) {
        return new ResolutionResult(null, null, null, null, null, true, null, null,
                new ResolutionError(message, suggestions));
    }

    private static FlowWeaverResponse response(Map<String, ResolutionResult> resolutions) {
        RequestDTO requestDTO = new RequestDTO();
        requestDTO.setId("ID");
        requestDTO.setGroup("GROUP");
        requestDTO.setCode("CODE");
        requestDTO.setResolutions(resolutions);

        FlowWeaverResponse response = new FlowWeaverResponse();
        response.setRequestDTO(requestDTO);
        response.setFields(new HashMap<>());
        return response;
    }

    private List<String> loggedMessages() {
        String currentThread = Thread.currentThread().getName();
        return appender.list.stream()
                .filter(event -> currentThread.equals(event.getThreadName()))
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
    }
}
