package mx.bastekor.flowweaver.functional.events.order_events.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderEventConstants {

    public static final String GROUP = "ORDER-EVENTS";
    public static final String PUBLISH_ORDER_EVENT = "PUBLISH-ORDER-EVENT";
    public static final String REPLAY_ORDER_EVENT = "REPLAY-ORDER-EVENT";
    public static final String STORE_ORDER_EVENT = "STORE-ORDER-EVENT";
    public static final String NOTIFY_ORDER_EVENT = "NOTIFY-ORDER-EVENT";
    public static final String LEGACY_EVENT_MAP = "LEGACY-EVENT-MAP";

    public static final String DEFAULT_DESCRIPTION = "Publicación de evento de pedido";
    public static final String DEFAULT_VALUE = "SIN-RESULTADO";
    public static final String DEFAULT_EXCEPTION = "Fallo al publicar";
}
