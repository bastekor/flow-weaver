package mx.bastekor.flowweaver.util;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    void normalizeInput_variants() {
        assertEquals("args0", Util.normalizeInput("arg[0]"));
        assertEquals("args1", Util.normalizeInput("ARGS1"));
        assertEquals("args2", Util.normalizeInput("arg_2"));
        assertEquals("args3", Util.normalizeInput("args-3"));
        assertEquals("args2.items[0]", Util.normalizeInput("arg_2.items[0]"));
    }
}