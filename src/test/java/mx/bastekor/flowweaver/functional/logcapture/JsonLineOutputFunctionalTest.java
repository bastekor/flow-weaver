package mx.bastekor.flowweaver.functional.logcapture;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * modo {@code JSON_LINE}: una sola línea JSON compacta con el frame filtrado y
 * las resoluciones agrupadas por entrada/salida.
 */
@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.frame.output-mode=JSON_LINE",
        "flow-weaver.frame.show-errors=true"
})
class JsonLineOutputFunctionalTest {

    private static final ObjectMapper JSON = new ObjectMapper();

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
    void bindsJsonLineOutputModeAndShowErrors() {
        assertEquals(OutputMode.JSON_LINE, frameProperties.getOutputMode());
        assertTrue(frameProperties.isShowErrors());
    }

    @Test
    void emitsOneJsonLineWithZeroErrorsWhenThereAreNoResolutions() throws Exception {
        FlowWeaverResponse response = response(Map.of());
        response.getFields().put("fw_request_id", "abc-123");

        resultHandler.handle(response);

        List<String> messages = loggedMessages();
        assertEquals(1, messages.size());
        String message = messages.get(0);
        assertFalse(message.contains("\n"));
        assertFalse(message.contains("\r"));
        assertFalse(message.contains("\t"));

        JsonNode json = JSON.readTree(message);
        assertEquals("flow-weaver result", json.get("msg").asText());
        assertEquals("ID|GROUP|CODE", json.get("key").asText());
        assertEquals(1, json.get("fieldCount").asInt());
        assertEquals("abc-123", json.get("fields").get("fw_request_id").asText());
        assertEquals(0, json.get("errorCount").asInt());
        assertTrue(json.get("errors").isObject());
        assertEquals(0, json.get("errors").size());
    }

    @Test
    void emitsOneJsonLineWithGroupedErrorResolutions() throws Exception {
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("data_in_amount", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                null, true, "1ms", "amount", new ResolutionError("sin ruta", List.of("revisar request"))));
        resolutions.put("result", new ResolutionResult(
                "{\"response\":{\"id\":1}}", null, "response.id", "id",
                "1", false, "2ms", "response.id", new ResolutionError("fuera de rango", List.of())));
        FlowWeaverResponse response = response(resolutions);
        response.getFields().put("fw_request_id", "abc-123");

        resultHandler.handle(response);

        List<String> messages = loggedMessages();
        assertEquals(1, messages.size());

        JsonNode json = JSON.readTree(messages.get(0));
        assertEquals(2, json.get("errorCount").asInt());
        assertEquals("{\"_fields\":{\"amount\":10}}",
                json.get("errors").get("jsonReq").get("snapshot").asText());
        assertEquals("{\"response\":{\"id\":1}}",
                json.get("errors").get("jsonRes").get("snapshot").asText());

        JsonNode input = json.get("errors").get("jsonReq").get("resolutions").get(0);
        assertEquals(1, input.get("n").asInt());
        assertEquals("data_in_amount", input.get("key").asText());
        assertEquals("sin ruta", input.get("error").get("message").asText());
        assertEquals("revisar request", input.get("error").get("suggestions").get(0).asText());

        JsonNode output = json.get("errors").get("jsonRes").get("resolutions").get(0);
        assertEquals(2, output.get("n").asInt());
        assertEquals("result", output.get("key").asText());
        assertEquals("fuera de rango", output.get("error").get("message").asText());
        assertEquals(0, output.get("error").get("suggestions").size());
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
