package mx.bastekor.flowweaver.functional.logcapture;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import mx.bastekor.flowweaver.config.FlowWeaverConfig;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.dto.FlowWeaverResponse;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.OutputMode;
import mx.bastekor.flowweaver.functional.support.SafeListAppender;
import mx.bastekor.flowweaver.handler.FlowWeaverResultHandler;
import mx.bastekor.flowweaver.handler.LoggingFlowWeaverResultHandler;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.TestPropertySource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica el pipeline real (binding + handler + resolver + formatter) del
 * modo {@code LOG_FMT}: una línea de resultado y una línea independiente por
 * cada resolución fallida.
 */
@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.frame.output-mode=LOG_FMT",
        "flow-weaver.frame.show-errors=true"
})
class LogFmtOutputFunctionalTest {

    @Autowired
    private FlowWeaverResultHandler resultHandler;

    @Autowired
    private FlowWeaverFrameProperties frameProperties;

    private Logger logger;
    private SafeListAppender appender;

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(LoggingFlowWeaverResultHandler.class);
        appender = new SafeListAppender();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void bindsLogFmtOutputModeAndShowErrors() {
        assertEquals(OutputMode.LOG_FMT, frameProperties.getOutputMode());
        assertTrue(frameProperties.isShowErrors());
    }

    @Test
    void emitsOnlyTheResultLineWhenThereAreNoErrors() {
        FlowWeaverResponse response = response(Map.of());
        response.getFields().put("fw_request_id", "abc-123");

        resultHandler.handle(response);

        assertEquals(List.of("msg=\"flow-weaver result\" fw_request_id=abc-123"), loggedMessages());
    }

    @Test
    void emitsOneResultLineAndOneLinePerFailedResolution() {
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("amount", resolution("no se pudo resolver", List.of("revisar request")));
        resolutions.put("clientId", resolution("cliente inválido", List.of()));
        FlowWeaverResponse response = response(resolutions);
        response.getFields().put("fw_request_id", "abc-123");

        resultHandler.handle(response);

        List<String> messages = loggedMessages();
        assertEquals(3, messages.size());
        assertEquals("msg=\"flow-weaver result\" fw_request_id=abc-123", messages.get(0));
        assertEquals("msg=\"flow-weaver error\" key=amount message=\"no se pudo resolver\" suggestion_0=\"revisar request\"",
                messages.get(1));
        assertEquals("msg=\"flow-weaver error\" key=clientId message=\"cliente inválido\"", messages.get(2));
        assertFalse(messages.stream().anyMatch(message -> message.contains("\n")));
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
        response.setFields(new LinkedHashMap<>());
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
