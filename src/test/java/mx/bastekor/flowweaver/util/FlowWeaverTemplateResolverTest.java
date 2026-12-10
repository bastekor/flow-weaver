package mx.bastekor.flowweaver.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;
import static mx.bastekor.flowweaver.enums.OutputMode.ERROR_DIAG;
import static mx.bastekor.flowweaver.enums.OutputMode.JSON_LINE;
import static mx.bastekor.flowweaver.enums.OutputMode.LOG_FMT;
import static mx.bastekor.flowweaver.enums.OutputMode.SINGLE_LINE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlowWeaverTemplateResolverTest {

    private static final String HASH = "#".repeat(50);
    private static final String DASH = "-".repeat(50);
    private static final ObjectMapper JSON = new ObjectMapper();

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

    @Test
    void resolvesErrorDiagIntoOneBannerWithOnlyErrorResolutions() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(ERROR_DIAG);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("z_output", new ResolutionResult(
                "{\"response\":{\"id\":1}}", null, "response.id", "id",
                "1", false, "2ms", "response.id", new ResolutionError("fuera de rango", List.of())));
        resolutions.put("a_input", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                null, true, "1ms", "amount", new ResolutionError("sin ruta", List.of("revisar request"))));
        resolutions.put("ok", new ResolutionResult());

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties);

        assertEquals(1, messages.size());
        assertEquals(String.join("\n",
                "",
                HASH,
                " - Flow Weaver Result(ID|GROUP|CODE) [1]",
                "msg=\"flow-weaver result\" fw_request_id=abc",
                DASH,
                " - Flow Weaver Errors(ID|GROUP|CODE) [2]",
                "snapshot(jsonReq): {\"_fields\":{\"amount\":10}}",
                "\t * [1] key=a_input, fieldState=ABSENT",
                "\t\t rootScope=_fields",
                "\t\t expression=amount",
                "\t\t suggested=amount",
                "\t\t value=null",
                "\t\t fallback=true",
                "\t\t duration=1ms",
                "\t\t resolvedPath=amount",
                "\t\t # - error.message=\"sin ruta\"",
                "\t\t # - error.suggestion_0=\"revisar request\"",
                "snapshot(jsonRes): {\"response\":{\"id\":1}}",
                "\t * [2] key=z_output, fieldValue=1",
                "\t\t rootScope=null",
                "\t\t expression=response.id",
                "\t\t suggested=id",
                "\t\t value=1",
                "\t\t fallback=false",
                "\t\t duration=2ms",
                "\t\t resolvedPath=response.id",
                "\t\t # - error.message=\"fuera de rango\"",
                HASH), messages.get(0));
    }

    @Test
    void resolvesErrorDiagWithoutShowErrorsListingAllResolutions() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(ERROR_DIAG);
        properties.setShowErrors(false);
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("z_output", new ResolutionResult(
                "{\"response\":{\"id\":1}}", null, "response.id", "id",
                "1", false, "2ms", "response.id", new ResolutionError("fuera de rango", List.of())));
        resolutions.put("a_input", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                null, true, "1ms", "amount", new ResolutionError("sin ruta", List.of("revisar request"))));
        resolutions.put("ok", new ResolutionResult());

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties);

        assertEquals(1, messages.size());
        assertEquals(String.join("\n",
                "",
                HASH,
                " - Flow Weaver Result(ID|GROUP|CODE) [1]",
                "msg=\"flow-weaver result\" fw_request_id=abc",
                DASH,
                "snapshot(jsonReq): {\"_fields\":{\"amount\":10}}",
                "\t * [1] key=a_input",
                "\t\t rootScope=_fields",
                "\t\t expression=amount",
                "\t\t suggested=amount",
                "\t\t value=null",
                "\t\t fallback=true",
                "\t\t duration=1ms",
                "\t\t resolvedPath=amount",
                "\t * [2] key=ok",
                "\t\t rootScope=null",
                "\t\t expression=null",
                "\t\t suggested=null",
                "\t\t value=null",
                "\t\t fallback=false",
                "\t\t duration=null",
                "\t\t resolvedPath=null",
                "snapshot(jsonRes): {\"response\":{\"id\":1}}",
                "\t * [3] key=z_output",
                "\t\t rootScope=null",
                "\t\t expression=response.id",
                "\t\t suggested=id",
                "\t\t value=1",
                "\t\t fallback=false",
                "\t\t duration=2ms",
                "\t\t resolvedPath=response.id",
                HASH), messages.get(0));
    }

    @Test
    void resolvesErrorDiagWithShowErrorsAndNoErrorsAsZero() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(ERROR_DIAG);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("result", new ResolutionResult(
                "{\"response\":{\"id\":1}}", null, "response.id", "id",
                "1", false, "2ms", "response.id", null));
        resolutions.put("amount", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                "10", false, "1ms", "amount", null));

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties);

        assertEquals(1, messages.size());
        assertEquals(String.join("\n",
                "",
                HASH,
                " - Flow Weaver Result(ID|GROUP|CODE) [1]",
                "msg=\"flow-weaver result\" fw_request_id=abc",
                DASH,
                " - Flow Weaver Errors(ID|GROUP|CODE) [0]",
                "snapshot(jsonReq): {\"_fields\":{\"amount\":10}}",
                "\t * [1] key=amount",
                "\t\t rootScope=_fields",
                "\t\t expression=amount",
                "\t\t suggested=amount",
                "\t\t value=10",
                "\t\t fallback=false",
                "\t\t duration=1ms",
                "\t\t resolvedPath=amount",
                "snapshot(jsonRes): {\"response\":{\"id\":1}}",
                "\t * [2] key=result",
                "\t\t rootScope=null",
                "\t\t expression=response.id",
                "\t\t suggested=id",
                "\t\t value=1",
                "\t\t fallback=false",
                "\t\t duration=2ms",
                "\t\t resolvedPath=response.id",
                HASH), messages.get(0));
    }

    @Test
    void errorDiagClassifiesExceptionsAsOutput() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(ERROR_DIAG);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = Map.of(
                "exceptionMessage", new ResolutionResult(
                        "{\"exception\":{\"message\":\"BOOM\"}}", null, "exception.message", "message",
                        "BOOM", false, "1ms", "exception.message", new ResolutionError("boom", null)));

        List<String> messages = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties);

        assertEquals(1, messages.size());
        assertEquals(String.join("\n",
                "",
                HASH,
                " - Flow Weaver Result(ID|GROUP|CODE) [1]",
                "msg=\"flow-weaver result\" fw_request_id=abc",
                DASH,
                " - Flow Weaver Errors(ID|GROUP|CODE) [1]",
                "snapshot(jsonRes): {\"exception\":{\"message\":\"BOOM\"}}",
                "\t * [1] key=exceptionMessage, fieldValue=BOOM",
                "\t\t rootScope=null",
                "\t\t expression=exception.message",
                "\t\t suggested=message",
                "\t\t value=BOOM",
                "\t\t fallback=false",
                "\t\t duration=1ms",
                "\t\t resolvedPath=exception.message",
                "\t\t # - error.message=\"boom\"",
                HASH), messages.get(0));
    }

    @Test
    void errorDiagCountsOnlyFilteredFieldsAndKeepsExcludedResolutions() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(ERROR_DIAG);
        properties.setShowErrors(false);
        properties.setExcludedKeys(List.of("secret"));
        properties.setSkipNulls(true);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("secret", "no debe aparecer");
        fields.put("nullValue", null);
        fields.put("kept", "visible");
        Map<String, ResolutionResult> resolutions = Map.of("secret", new ResolutionResult(
                "{\"_fields\":{\"secret\":\"x\"}}", "_fields", "secret", "secret",
                null, true, "1ms", "secret", new ResolutionError("falla", List.of())));

        List<String> messages = resolver.resolve("ID|GROUP|CODE", fields, resolutions, properties);

        assertEquals(1, messages.size());
        assertTrue(messages.get(0).contains(" - Flow Weaver Result(ID|GROUP|CODE) [1]"));
        assertTrue(messages.get(0).contains("msg=\"flow-weaver result\" kept=visible"));
        assertTrue(messages.get(0).contains("\t * [1] key=secret"));
        assertFalse(messages.get(0).contains("secret=no debe aparecer"));
    }

    @Test
    void resolvesJsonLineWithoutErrorsIntoOneLine() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(JSON_LINE);
        properties.setShowErrors(false);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("fw_request_id", "abc-123");
        fields.put("process_status", "INTERNAL_SUCCESS");

        List<String> messages = resolver.resolve("ID|GROUP|CODE", fields, Map.of(), properties);

        assertEquals(1, messages.size());
        assertEquals("{\"msg\":\"flow-weaver result\",\"key\":\"ID|GROUP|CODE\",\"fieldCount\":2,"
                + "\"fields\":{\"fw_request_id\":\"abc-123\",\"process_status\":\"INTERNAL_SUCCESS\"}}",
                messages.get(0));
        assertFalse(messages.get(0).contains("\n"));
        assertFalse(messages.get(0).contains("\r"));
        assertFalse(messages.get(0).contains("\t"));
    }

    @Test
    void resolvesJsonLineWithoutShowErrorsOmitsErrorsEvenWhenResolutionsFail() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(JSON_LINE);
        properties.setShowErrors(false);
        Map<String, ResolutionResult> resolutions = Map.of("amount", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                null, true, "1ms", "amount", new ResolutionError("sin ruta", List.of("revisar request"))));

        String json = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties).get(0);

        assertFalse(json.contains("errorCount"));
        assertFalse(json.contains("\"errors\""));
        assertFalse(json.contains("sin ruta"));
    }

    @Test
    void resolvesJsonLineWithShowErrorsAndOnlyFailedResolutions() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(JSON_LINE);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("z_output", new ResolutionResult(
                "{\"response\":{\"id\":1}}", null, "response.id", "id",
                "1", false, "2ms", "response.id", new ResolutionError("fuera de rango", List.of())));
        resolutions.put("m_ok", new ResolutionResult(
                "{\"_fields\":{\"clientId\":\"C1\"}}", "_fields", "clientId", "clientId",
                "C1", false, "1ms", "clientId", null));
        resolutions.put("a_input", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                null, true, "1ms", "amount", new ResolutionError("sin ruta", List.of("revisar request"))));

        String json = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc-123"), resolutions, properties).get(0);

        assertEquals("{\"msg\":\"flow-weaver result\",\"key\":\"ID|GROUP|CODE\",\"fieldCount\":1,"
                + "\"fields\":{\"fw_request_id\":\"abc-123\"},\"errorCount\":2,"
                + "\"errors\":{"
                + "\"jsonReq\":{\"snapshot\":\"{\\\"_fields\\\":{\\\"amount\\\":10}}\","
                + "\"resolutions\":[{\"n\":1,\"key\":\"a_input\",\"rootScope\":\"_fields\","
                + "\"expression\":\"amount\",\"suggested\":\"amount\",\"value\":null,\"fallback\":true,"
                + "\"duration\":\"1ms\",\"resolvedPath\":\"amount\","
                + "\"error\":{\"message\":\"sin ruta\",\"suggestions\":[\"revisar request\"]}}]},"
                + "\"jsonRes\":{\"snapshot\":\"{\\\"response\\\":{\\\"id\\\":1}}\","
                + "\"resolutions\":[{\"n\":2,\"key\":\"z_output\",\"rootScope\":null,"
                + "\"expression\":\"response.id\",\"suggested\":\"id\",\"value\":\"1\",\"fallback\":false,"
                + "\"duration\":\"2ms\",\"resolvedPath\":\"response.id\","
                + "\"error\":{\"message\":\"fuera de rango\",\"suggestions\":[]}}]}}}", json);
    }

    @Test
    void resolvesJsonLineWithShowErrorsAndNoErrorsListingAllResolutions() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(JSON_LINE);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = new LinkedHashMap<>();
        resolutions.put("result", new ResolutionResult(
                "{\"response\":{\"id\":1}}", null, "response.id", "id",
                "1", false, "2ms", "response.id", null));
        resolutions.put("amount", new ResolutionResult(
                "{\"_fields\":{\"amount\":10}}", "_fields", "amount", "amount",
                "10", false, "1ms", "amount", null));

        String json = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc-123"), resolutions, properties).get(0);

        assertEquals("{\"msg\":\"flow-weaver result\",\"key\":\"ID|GROUP|CODE\",\"fieldCount\":1,"
                + "\"fields\":{\"fw_request_id\":\"abc-123\"},\"errorCount\":0,"
                + "\"errors\":{"
                + "\"jsonReq\":{\"snapshot\":\"{\\\"_fields\\\":{\\\"amount\\\":10}}\","
                + "\"resolutions\":[{\"n\":1,\"key\":\"amount\",\"rootScope\":\"_fields\","
                + "\"expression\":\"amount\",\"suggested\":\"amount\",\"value\":\"10\",\"fallback\":false,"
                + "\"duration\":\"1ms\",\"resolvedPath\":\"amount\"}]},"
                + "\"jsonRes\":{\"snapshot\":\"{\\\"response\\\":{\\\"id\\\":1}}\","
                + "\"resolutions\":[{\"n\":2,\"key\":\"result\",\"rootScope\":null,"
                + "\"expression\":\"response.id\",\"suggested\":\"id\",\"value\":\"1\",\"fallback\":false,"
                + "\"duration\":\"2ms\",\"resolvedPath\":\"response.id\"}]}}}", json);
    }

    @Test
    void jsonLineFiltersFieldsButKeepsExcludedResolutions() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(JSON_LINE);
        properties.setShowErrors(true);
        properties.setExcludedKeys(List.of("secret"));
        properties.setSkipNulls(true);
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("secret", "no debe aparecer");
        fields.put("nullValue", null);
        fields.put("kept", "visible");
        Map<String, ResolutionResult> resolutions = Map.of("secret", new ResolutionResult(
                "{\"_fields\":{\"secret\":\"x\"}}", "_fields", "secret", "secret",
                null, true, "1ms", "secret", new ResolutionError("falla", List.of())));

        String json = resolver.resolve("ID|GROUP|CODE", fields, resolutions, properties).get(0);

        assertTrue(json.contains("\"fieldCount\":1"));
        assertTrue(json.contains("\"fields\":{\"kept\":\"visible\"}"));
        assertTrue(json.contains("\"key\":\"secret\""));
        assertFalse(json.contains("no debe aparecer"));
    }

    @Test
    void jsonLineClassifiesExceptionAsOutputAndKeepsSnapshotAsText() throws Exception {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(JSON_LINE);
        properties.setShowErrors(true);
        Map<String, ResolutionResult> resolutions = Map.of(
                "exceptionMessage", new ResolutionResult(
                        "{\"exception\":{\"message\":\"BOOM\"}}", null, "exception.message", "message",
                        "BOOM", false, "1ms", "exception.message", new ResolutionError("boom", null)));

        String json = resolver.resolve("ID|GROUP|CODE", Map.of("fw_request_id", "abc"), resolutions, properties).get(0);
        JsonNode root = JSON.readTree(json);

        assertEquals(1, root.get("errorCount").asInt());
        assertTrue(root.get("errors").has("jsonRes"));
        assertFalse(root.get("errors").has("jsonReq"));
        assertEquals("{\"exception\":{\"message\":\"BOOM\"}}",
                root.get("errors").get("jsonRes").get("snapshot").asText());
        assertTrue(root.get("errors").get("jsonRes").get("snapshot").isTextual());
        assertEquals("exception.message",
                root.get("errors").get("jsonRes").get("resolutions").get(0).get("expression").asText());
    }

    private static ResolutionResult resolution(String message, List<String> suggestions) {
        return new ResolutionResult(null, null, null, null, null, true, null, null,
                new ResolutionError(message, suggestions));
    }
}
