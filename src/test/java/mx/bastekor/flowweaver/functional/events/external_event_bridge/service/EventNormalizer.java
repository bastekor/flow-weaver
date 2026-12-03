package mx.bastekor.flowweaver.functional.events.external_event_bridge.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.IncomingEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.NormalizedEvent;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.exception.UnmappableEventException;
import org.springframework.stereotype.Service;

@Service("bridgeEventNormalizer")
public class EventNormalizer {

    @AuditTrail(
            businessLogCode = BridgeEventConstants.BRIDGE_EXTERNAL_EVENT,
            code = BridgeEventConstants.NORMALIZE_EVENT,
            mode = Mode.DYNAMIC,
            defaultValue = "SIN-PAYLOAD",
            exception = "exception.message",
            defaultException = "Evento no mapeado"
    )
    public NormalizedEvent normalize(IncomingEvent event) {
        if (event.getPayload() == null || event.getPayload().isBlank()) {
            throw new UnmappableEventException("Payload vacío: " + event.getEventId());
        }
        return new NormalizedEvent(event.getEventId(), event.getPayload().trim(), "BASE");
    }
}
