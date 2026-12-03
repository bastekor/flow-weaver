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
import mx.bastekor.flowweaver.util.FrameFormatter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.MAPPED_DURATION;
import static mx.bastekor.flowweaver.constant.FlowWeaverConstants.METHOD_DURATION;
import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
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
        FrameFormatter formatter = mock(FrameFormatter.class);
        when(formatter.format(anyMap(), same(properties)))
                .thenThrow(new FlowWeaverException("entrySeparator ('|') and pairSeparator ('|') must differ", INTERNAL_ERROR, true));
        LoggingFlowWeaverResultHandler handler = new LoggingFlowWeaverResultHandler(properties, formatter);

        assertThrows(FlowWeaverException.class, () -> handler.handle(response(Map.of())));

        assertEquals(DUAL_LINE, properties.getOutputMode());
        assertEquals("|", properties.getEntrySeparator());
        assertEquals("=", properties.getPairSeparator());
    }

    @Test
    void passesThroughFieldsAlreadyResolvedByTheService() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        FrameFormatter formatter = mock(FrameFormatter.class);
        when(formatter.format(anyMap(), same(properties))).thenReturn("frame");
        LoggingFlowWeaverResultHandler handler = new LoggingFlowWeaverResultHandler(properties, formatter);
        FlowWeaverResponse response = response(Map.of());
        Map<String, Object> fields = new HashMap<>();
        fields.put(METHOD_DURATION, "10ms");
        fields.put(MAPPED_DURATION, "5ms");
        response.setFields(fields);

        handler.handle(response);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> fieldsCaptor = ArgumentCaptor.forClass(Map.class);
        org.mockito.Mockito.verify(formatter).format(fieldsCaptor.capture(), same(properties));
        assertEquals("10ms", fieldsCaptor.getValue().get(METHOD_DURATION));
        assertEquals("5ms", fieldsCaptor.getValue().get(MAPPED_DURATION));
    }

    @Test
    void showErrorsControlsTheErrorSection() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        FrameFormatter formatter = mock(FrameFormatter.class);
        when(formatter.format(anyMap(), same(properties))).thenReturn("frame");
        LoggingFlowWeaverResultHandler handler = new LoggingFlowWeaverResultHandler(properties, formatter);
        Map<String, ResolutionResult> resolutions = Map.of(
                "amount", new ResolutionResult(null, null, null, null, null, true, null, null,
                        new ResolutionError("no se pudo resolver", List.of("revisar request"))));

        handler.handle(response(resolutions));
        assertFalse(loggedMessage().contains("Flow Weaver Errors"));

        appender.list.clear();
        properties.setShowErrors(true);

        handler.handle(response(resolutions));
        assertTrue(loggedMessage().contains(" - Flow Weaver Errors(ID|GROUP|CODE)"));
        assertTrue(loggedMessage().contains("message=no se pudo resolver"));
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

    private String loggedMessage() {
        String currentThread = Thread.currentThread().getName();
        List<ILoggingEvent> events = appender.list.stream()
                .filter(event -> currentThread.equals(event.getThreadName()))
                .toList();
        assertTrue(!events.isEmpty(), "No se capturó ningún log en el hilo actual");
        return events.get(events.size() - 1).getFormattedMessage();
    }
}
