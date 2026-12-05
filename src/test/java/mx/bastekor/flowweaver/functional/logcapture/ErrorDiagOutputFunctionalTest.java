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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica el pipeline real (binding + handler + resolver + formatter) del
 * modo {@code ERROR_DIAG}: un solo banner con la línea de resultado y el
 * diagnóstico agrupado, con el {@code snapshot} una sola vez por grupo.
 */
@SpringBootTest(classes = FlowWeaverConfig.class, webEnvironment = WebEnvironment.NONE)
@TestPropertySource(properties = {
        "flow-weaver.frame.output-mode=ERROR_DIAG",
        "flow-weaver.frame.show-errors=true"
})
class ErrorDiagOutputFunctionalTest {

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
    void bindsErrorDiagOutputModeAndShowErrors() {
        assertEquals(OutputMode.ERROR_DIAG, frameProperties.getOutputMode());
        assertTrue(frameProperties.isShowErrors());
    }

    @Test
    void emitsBannerWithZeroErrorsWhenThereAreNoErrors() {
        FlowWeaverResponse response = response(Map.of());
        response.getFields().put("fw_request_id", "abc-123");

        resultHandler.handle(response);

        List<String> messages = loggedMessages();
        assertEquals(1, messages.size());
        String banner = messages.get(0);
        assertTrue(banner.contains(" - Flow Weaver Result(ID|GROUP|CODE) [1]"));
        assertTrue(banner.contains("msg=\"flow-weaver result\" fw_request_id=abc-123"));
        assertTrue(banner.contains(" - Flow Weaver Errors(ID|GROUP|CODE) [0]"));
    }

    @Test
    void emitsOneBannerWithGroupedErrorResolutions() {
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("data_in_amount", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                null, true, "1ms", "amount", new ResolutionError("no se pudo resolver", List.of("revisar request"))));
        resolutions.put("result", new ResolutionResult(
                "{\"response\":{\"id\":1}}", null, "response.id", "id",
                "1", false, "2ms", "response.id", new ResolutionError("fuera de rango", List.of())));
        FlowWeaverResponse response = response(resolutions);
        response.getFields().put("fw_request_id", "abc-123");

        resultHandler.handle(response);

        List<String> messages = loggedMessages();
        assertEquals(1, messages.size());
        String banner = messages.get(0);
        assertTrue(banner.contains(" - Flow Weaver Result(ID|GROUP|CODE) [1]"));
        assertTrue(banner.contains("msg=\"flow-weaver result\" fw_request_id=abc-123"));
        assertTrue(banner.contains(" - Flow Weaver Errors(ID|GROUP|CODE) [2]"));
        assertTrue(banner.contains("snapshot(jsonReq): {\"_fields\":{\"amount\":10}}"));
        assertTrue(banner.contains("\t * [1] key=data_in_amount, fieldState=ABSENT\n"));
        assertTrue(banner.contains("\t\t # - error.suggestion_0=\"revisar request\""));
        assertTrue(banner.contains("snapshot(jsonRes): {\"response\":{\"id\":1}}"));
        assertTrue(banner.contains("\t * [2] key=result, fieldValue=1\n"));
        assertTrue(banner.contains("\t\t # - error.message=\"fuera de rango\""));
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
