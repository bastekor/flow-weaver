package mx.bastekor.flowweaver.functional.support;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * {@link ListAppender} whose backing list is safe to iterate while the
 * asynchronous handler keeps writing log events.
 */
public final class SafeListAppender extends ListAppender<ILoggingEvent> {

    public SafeListAppender() {
        this.list = new CopyOnWriteArrayList<>();
    }
}
