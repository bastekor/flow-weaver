package mx.bastekor.flowweaver.functional.events.external_event_bridge.listener;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.dto.BridgeCompletedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component("bridgeForwardListener")
public class BridgeForwardListener {

    @AuditTrail(
            businessLogCode = BridgeEventConstants.BRIDGE_EXTERNAL_EVENT,
            code = BridgeEventConstants.FORWARD_EVENT,
            description = "args[0].eventId",
            defaultDescription = "Sin evento",
            value = "response",
            defaultValue = "NO-REENVIADO"
    )
    @EventListener
    public String forward(BridgeCompletedEvent event) {
        return "REENVIADO-" + event.getEventId();
    }
}
