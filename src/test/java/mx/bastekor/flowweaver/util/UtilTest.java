package mx.bastekor.flowweaver.util;

import mx.bastekor.flowweaver.resolver.ResolutionError;
import mx.bastekor.flowweaver.resolver.ResolutionResult;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class UtilTest {

    @Test
    void testGetDuration_ZeroDuration() {
        Instant now = Instant.now();
        String result = Util.getDuration(now, now);
        assertEquals("0ms", result);
    }

    @Test
    void testGetDuration_OnlyMilliseconds() {
        Instant start = Instant.parse("2024-01-01T00:00:00.000Z");
        Instant end = Instant.parse("2024-01-01T00:00:00.123Z");
        String result = Util.getDuration(start, end);
        assertEquals("123ms", result);
    }

    @Test
    void testGetDuration_SecondsAndMilliseconds() {
        Instant start = Instant.parse("2024-01-01T00:00:00.000Z");
        Instant end = Instant.parse("2024-01-01T00:00:05.250Z");
        String result = Util.getDuration(start, end);
        assertEquals("5s 250ms", result);
    }

    @Test
    void testGetDuration_MinutesSecondsMilliseconds() {
        Instant start = Instant.parse("2024-01-01T00:00:00.000Z");
        Instant end = Instant.parse("2024-01-01T00:02:03.456Z");
        String result = Util.getDuration(start, end);
        assertEquals("2m 3s 456ms", result);
    }

    @Test
    void testGetDuration_EndBeforeStart() {
        Instant start = Instant.parse("2024-01-01T00:00:10.000Z");
        Instant end = Instant.parse("2024-01-01T00:00:00.000Z");
        String result = Util.getDuration(start, end);
        assertEquals("-10s 0ms", result);
    }

    @Test
    void testGetDuration_HoursMinutesSecondsMillis() {
        Instant start = Instant.parse("2024-01-01T00:00:00.000Z");
        Instant end = Instant.parse("2024-01-01T01:02:03.004Z");
        String result = Util.getDuration(start, end);
        assertEquals("1h 2m 3s 4ms", result);
    }

    @Test
    void testGetDuration_OnlyMinutesNoSeconds() {
        Instant start = Instant.parse("2024-01-01T00:00:00.000Z");
        Instant end = Instant.parse("2024-01-01T00:05:00.000Z");
        String result = Util.getDuration(start, end);
        assertEquals("5m 0s 0ms", result);
    }

    @Test
    void testGetDuration_HoursAndMinutesExact() {
        Instant start = Instant.parse("2024-01-01T00:00:00.000Z");
        Instant end = Instant.parse("2024-01-01T01:30:00.000Z");
        String result = Util.getDuration(start, end);
        assertEquals("1h 30m 0s 0ms", result);
    }

    @Test
    void printFormatOfTheResultUsesFixedMarkers() {
        String result = Util.printFormatOfTheResult("ID|GROUP|CODE", "a|b\n1|2", false, Map.of());

        assertTrue(result.startsWith("\n" + "#".repeat(50) + "\n"));
        assertTrue(result.contains("\n - Flow Weaver Result(ID|GROUP|CODE)\n"));
        assertTrue(result.contains("a|b\n1|2"));
        assertFalse(result.contains("Flow Weaver Errors"));
        assertTrue(result.endsWith("#".repeat(50)));
    }

    @Test
    void printFormatOfTheResultIncludesOnlyResolutionsWithError() {
        Map<String, ResolutionResult> resolutions = Map.of(
                "amount", new ResolutionResult(null, null, null, null, null, true, null, null,
                        new ResolutionError("no se pudo resolver", List.of("revisar request", "revisar expresión"))),
                "clientId", new ResolutionResult());

        String result = Util.printFormatOfTheResult("ID|GROUP|CODE", "frame", true, resolutions);

        assertTrue(result.contains(" - Flow Weaver Errors(ID|GROUP|CODE)"));
        assertTrue(result.contains("\t * key=amount, message=no se pudo resolver"));
        assertTrue(result.contains("\t\t - suggestion=revisar request"));
        assertTrue(result.contains("\t\t - suggestion=revisar expresión"));
        assertFalse(result.contains("key=clientId"));
    }

    @Test
    void printFormatOfTheResultHidesErrorsWhenDisabled() {
        Map<String, ResolutionResult> resolutions = Map.of(
                "amount", new ResolutionResult(null, null, null, null, null, true, null, null,
                        new ResolutionError("no se pudo resolver", List.of("revisar request"))));

        String result = Util.printFormatOfTheResult("ID|GROUP|CODE", "frame", false, resolutions);

        assertFalse(result.contains("Flow Weaver Errors"));
        assertFalse(result.contains("message=no se pudo resolver"));
    }
}