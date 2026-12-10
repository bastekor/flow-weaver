package mx.bastekor.flowweaver.functional.events.external_event_bridge.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.NormalizedEvent;
import org.springframework.stereotype.Service;

@Service("bridgeEventEnricher")
public class EventEnricher {

    @AuditTrail(
            businessLogCode = BridgeEventConstants.BRIDGE_EXTERNAL_EVENT,
            code = BridgeEventConstants.ENRICH_EVENT,
            description = "args[0].eventId",
            defaultDescription = "Sin evento",
            value = "response.tags",
            defaultValue = "SIN-TAGS"
    )
    public NormalizedEvent enrich(NormalizedEvent event) {
        return new NormalizedEvent(event.getEventId(), event.getPayload(), "BASE,EXT");
    }
}
