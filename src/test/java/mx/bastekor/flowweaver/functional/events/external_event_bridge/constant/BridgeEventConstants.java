package mx.bastekor.flowweaver.functional.events.external_event_bridge.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BridgeEventConstants {

    public static final String GROUP = "EXTERNAL-EVENT-BRIDGE";
    public static final String BRIDGE_EXTERNAL_EVENT = "BRIDGE-EXTERNAL-EVENT";
    public static final String REPLAY_BRIDGE = "REPLAY-BRIDGE";
    public static final String NORMALIZE_EVENT = "NORMALIZE-EVENT";
    public static final String ENRICH_EVENT = "ENRICH-EVENT";
    public static final String FORWARD_EVENT = "FORWARD-EVENT";
    public static final String LEGACY_BRIDGE_MAP = "LEGACY-BRIDGE-MAP";

    public static final String DEFAULT_DESCRIPTION = "Puente de eventos externos";
    public static final String DEFAULT_VALUE = "SIN-RESULTADO";
    public static final String DEFAULT_EXCEPTION = "Fallo en el puente";
}
