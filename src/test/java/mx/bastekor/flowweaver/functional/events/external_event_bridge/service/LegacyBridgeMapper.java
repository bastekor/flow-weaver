package mx.bastekor.flowweaver.functional.events.external_event_bridge.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.events.external_event_bridge.constant.BridgeEventConstants;
import org.springframework.stereotype.Service;

@Service("legacyBridgeEventMapper")
public class LegacyBridgeMapper {

    /** DYNAMIC sin entrada en la configuración: fuerza el DTO por default de la librería. */
    @AuditTrail(
            businessLogCode = BridgeEventConstants.BRIDGE_EXTERNAL_EVENT,
            code = BridgeEventConstants.LEGACY_BRIDGE_MAP,
            mode = Mode.DYNAMIC,
            defaultValue = "0"
    )
    public String legacyMap(String eventId) {
        return eventId.toLowerCase();
    }
}
