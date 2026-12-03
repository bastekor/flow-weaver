package mx.bastekor.flowweaver.util;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import mx.bastekor.flowweaver.config.properties.FlowWeaverFrameProperties;
import mx.bastekor.flowweaver.enums.OutputMode;
import mx.bastekor.flowweaver.exception.FlowWeaverException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static mx.bastekor.flowweaver.enums.StatusEnum.INTERNAL_ERROR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrameFormatterTest {

    private final FrameFormatter formatter = new FrameFormatter();

    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void attachAppender() {
        logger = (Logger) LoggerFactory.getLogger(FrameFormatter.class);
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
    void formatsDualLineByDefault() {
        assertEquals("a|b\n1|2", formatter.format(fieldsOf("a", "1", "b", "2"), new FlowWeaverFrameProperties()));
    }

    @Test
    void formatsSingleLineWithConfiguredSeparators() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(OutputMode.SINGLE_LINE);
        properties.setEntrySeparator(";");
        properties.setPairSeparator(":");

        assertEquals("a:1;b:2", formatter.format(fieldsOf("a", "1", "b", "2"), properties));
    }

    @Test
    void rejectsEqualSeparatorsInSingleLine() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setOutputMode(OutputMode.SINGLE_LINE);
        properties.setEntrySeparator("|");
        properties.setPairSeparator("|");

        FlowWeaverException exception = assertThrows(
                FlowWeaverException.class,
                () -> formatter.format(fieldsOf("a", "1"), properties));

        assertEquals(INTERNAL_ERROR, exception.getStatus());
        assertTrue(exception.isRecoverable());
        assertEquals("entrySeparator ('|') and pairSeparator ('|') must differ", exception.getMessage());
    }

    @Test
    void skipsNullsAndBlanksWhenEnabled() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setSkipNulls(true);
        properties.setSkipBlanks(true);
        Map<String, Object> fields = fieldsOf("a", "1");
        fields.put("b", null);
        fields.put("c", "   ");
        fields.put("d", "2");

        assertEquals("a|d\n1|2", formatter.format(fields, properties));
    }

    @Test
    void skipsOnlyNullsWhenSkipNullsEnabled() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setSkipNulls(true);
        Map<String, Object> fields = fieldsOf("a", "1");
        fields.put("b", null);
        fields.put("c", "   ");
        fields.put("d", "2");

        assertEquals("a|c|d\n1|   |2", formatter.format(fields, properties));
    }

    @Test
    void skipsOnlyBlanksWhenSkipBlanksEnabled() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setSkipBlanks(true);
        Map<String, Object> fields = fieldsOf("a", "1");
        fields.put("b", null);
        fields.put("c", "   ");
        fields.put("d", "2");

        assertEquals("a|b|d\n1||2", formatter.format(fields, properties));
    }

    @Test
    void skipNullsAndBlanksTakesPrecedenceOverIndividualFlags() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setSkipNulls(false);
        properties.setSkipBlanks(false);
        properties.setSkipNullsAndBlanks(true);
        Map<String, Object> fields = fieldsOf("a", "1");
        fields.put("b", null);
        fields.put("c", "   ");
        fields.put("d", "2");

        assertEquals("a|d\n1|2", formatter.format(fields, properties));
    }

    @Test
    void excludesScopedDataKeysByAddingTheirGroupPrefix() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setExcludeDataInKeys(List.of("userId"));
        properties.setExcludeDataOutKeys(List.of("userId"));
        properties.setExcludeDataInOutKeys(List.of("userId"));
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("data_in_userId", "in");
        fields.put("data_out_userId", "out");
        fields.put("data_in_out_userId", "inOut");
        fields.put("request_id", "id");

        assertEquals("request_id\nid", formatter.format(fields, properties));
    }

    @Test
    void excludesOnlyTheConfiguredDataGroup() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setExcludeDataInOutKeys(List.of("currency"));
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("data_in_currency", "in");
        fields.put("data_in_out_currency", "inOut");
        fields.put("data_out_currency", "out");

        assertEquals("data_in_currency|data_out_currency\nin|out", formatter.format(fields, properties));
    }

    @Test
    void scopedExclusionDoesNotRemoveTheBareDataKey() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setExcludeDataInKeys(List.of("amount"));
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("data_in", "keep");
        fields.put("data_in_amount", "10");

        assertEquals("data_in\nkeep", formatter.format(fields, properties));
    }

    @Test
    void warnsForMissingScopedKeyWithOriginalAndEffectiveKey() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setExcludeDataOutKeys(List.of("missing"));

        assertEquals("data_out_clientId\nCLIENT-1",
                formatter.format(fieldsOf("data_out_clientId", "CLIENT-1"), properties));

        assertEquals(1, appender.list.size());
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("exclude-data-out-keys"));
        assertTrue(message.contains("'missing'"));
        assertTrue(message.contains("data_out_missing"));
    }

    @Test
    void removesExcludedKeysPresentWithoutWarning() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setExcludedKeys(List.of("b"));

        assertEquals("a\n1", formatter.format(fieldsOf("a", "1", "b", "2"), properties));
        assertTrue(appender.list.isEmpty());
    }

    @Test
    void warnsOncePerMissingKeyAndEventWithoutDeduplication() {
        FlowWeaverFrameProperties properties = new FlowWeaverFrameProperties();
        properties.setExcludedKeys(List.of("a", "missing1", "missing2"));
        Map<String, Object> fields = fieldsOf("a", "1", "b", "2");

        assertEquals("b\n2", formatter.format(fields, properties));
        assertEquals(2, appender.list.size());
        assertEquals(Set.of(messageFor("missing1"), messageFor("missing2")), formattedMessages());
        assertEquals(1, countOf(messageFor("missing1")));
        assertEquals(1, countOf(messageFor("missing2")));

        formatter.format(fields, properties);

        assertEquals(4, appender.list.size());
        assertEquals(2, countOf(messageFor("missing1")));
        assertEquals(2, countOf(messageFor("missing2")));
    }

    private static Map<String, Object> fieldsOf(String keyA, Object valueA, String keyB, Object valueB) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put(keyA, valueA);
        fields.put(keyB, valueB);
        return fields;
    }

    private static Map<String, Object> fieldsOf(String key, Object value) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put(key, value);
        return fields;
    }

    private Set<String> formattedMessages() {
        return appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .collect(Collectors.toSet());
    }

    private long countOf(String message) {
        return appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .filter(message::equals)
                .count();
    }

    private static String messageFor(String key) {
        return "flow-weaver.frame.excluded-keys contiene '" + key
                + "' que no apareció en el frame; verifica el nombre de la clave o si el campo es condicional.";
    }
}
