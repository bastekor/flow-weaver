package mx.bastekor.flowweaver.functional.events.external_event_bridge.service;

import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.BridgeCompletedEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.IncomingEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.NormalizedEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.exception.UnmappableEventException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.DEFAULT_DESCRIPTION;
import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.DEFAULT_EXCEPTION;
import static mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants.DEFAULT_VALUE;

@Service("externalEventBridge")
public class ExternalEventBridge {

    @Autowired
    private EventNormalizer normalizer;

    @Autowired
    private EventEnricher enricher;

    @Autowired
    private ApplicationEventPublisher applicationEventPublisher;

    @BusinessLog(
            group = BridgeEventConstants.GROUP,
            code = BridgeEventConstants.BRIDGE_EXTERNAL_EVENT,
            mode = Mode.MERGED,
            description = "event.source",
            defaultDescription = DEFAULT_DESCRIPTION,
            value = "response.tags",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public NormalizedEvent bridge(IncomingEvent event) {
        NormalizedEvent normalized = normalizer.normalize(event);
        NormalizedEvent enriched = enricher.enrich(normalized);
        applicationEventPublisher.publishEvent(new BridgeCompletedEvent(enriched.getEventId(), enriched.getPayload()));
        return enriched;
    }

    @BusinessLog(
            group = BridgeEventConstants.GROUP,
            code = BridgeEventConstants.REPLAY_BRIDGE,
            value = "response",
            defaultValue = DEFAULT_VALUE
    )
    public String replay(String eventId) {
        return "REPLAY-" + eventId;
    }

    @BusinessLog(
            group = BridgeEventConstants.GROUP,
            code = BridgeEventConstants.BRIDGE_EXTERNAL_EVENT,
            mode = Mode.MERGED,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public String bridgeFailure(String eventId) {
        throw new UnmappableEventException("Payload vacío: " + eventId);
    }
}
