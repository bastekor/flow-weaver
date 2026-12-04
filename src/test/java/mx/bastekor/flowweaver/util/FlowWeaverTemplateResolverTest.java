package mx.bastekor.flowweaver.util;

import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.OutputMode.LOG_FMT;
import static mx.bastekor.flowweaver.enums.OutputMode.SINGLE_LINE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlowWeaverTemplateResolverTest {

    private final FlowWeaverTemplateResolver resolver = new FlowWeaverTemplateResolver(new FrameFormatter());

    @Test
    void resolvesDualLineIntoSingleBanner() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("a", "1"), Map.of(), properties);

        assertEquals(1, messages.size());
        assertTrue(messages.get(0).contains(" - Flow Weaver Result(ID|GROUP|CODE)"));
        assertTrue(messages.get(0).contains("a\n1"));
        assertEquals(DUAL_LINE, properties.getOutputMode());
    }

    @Test
    void resolvesSingleLineIntoSingleBanner() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(SINGLE_LINE);
        properties.setEntrySeparator(";");
        properties.setPairSeparator(":");

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("a", "1"), Map.of(), properties);

        assertEquals(1, messages.size());
        assertTrue(messages.get(0).contains(" - Flow Weaver Result(ID|GROUP|CODE)"));
        assertTrue(messages.get(0).contains("a:1"));
        assertFalse(messages.get(0).startsWith("msg="));
    }

    @Test
    void resolvesLogFmtWithoutErrorsIntoASingleLine() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(LOG_FMT);
        properties.setShowErrors(true);

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), Map.of(), properties);

        assertEquals(List.of("msg=\"flow-weaver result\" fw_request_id=abc"), messages);
    }

    @Test
    void resolvesLogFmtIntoOneResultAndOneErrorLine() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(LOG_FMT);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = Map.of(
                "amount", new ResolutionResult(null, null, null, null, null, true, null, null,
                        new ResolutionError("sin ruta", List.of("revisar"))));

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties);

        assertEquals(2, messages.size());
        assertTrue(messages.get(0).startsWith("msg=\"flow-weaver result\""));
        assertTrue(messages.get(1).startsWith("msg=\"flow-weaver error\""));
    }

    @Test
    void resolvesLogFmtWithOneLinePerFailedResolution() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(LOG_FMT);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("amount", resolution("sin ruta", List.of("revisar")));
        resolutions.put("clientId", resolution("sin cliente", List.of()));
        resolutions.put("ok", new ResolutionResult());

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties);

        assertEquals(3, messages.size());
        assertEquals("msg=\"flow-weaver result\" fw_request_id=abc", messages.get(0));
        assertEquals("msg=\"flow-weaver error\" key=amount message=\"sin ruta\" suggestion_0=revisar", messages.get(1));
        assertEquals("msg=\"flow-weaver error\" key=clientId message=\"sin cliente\"", messages.get(2));
    }

    @Test
    void logFmtDoesNotComposeTheBanner() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(LOG_FMT);
        properties.setShowErrors(false);

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("a", "1"), Map.of(), properties);

        assertEquals(1, messages.size());
        assertFalse(messages.get(0).contains("#"));
        assertFalse(messages.get(0).contains("Flow Weaver Result("));
        assertFalse(messages.get(0).contains("\n"));
    }

    private static ResolutionResult resolution(String message, List<String> suggestions) {
        return new ResolutionResult(null, null, null, null, null, true, null, null,
                new ResolutionError(message, suggestions));
    }
}
