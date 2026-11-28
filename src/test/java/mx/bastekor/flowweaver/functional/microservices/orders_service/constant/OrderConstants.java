package mx.bastekor.flowweaver.functional.microservices.orders_service.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderConstants {

    public static final String GROUP = "ORDERS";
    public static final String CREATE_ORDER = "CREATE-ORDER";
    public static final String CANCEL_ORDER = "CANCEL-ORDER";
    public static final String HEALTH_CHECK = "HEALTH-CHECK";
    public static final String RESERVE_STOCK = "RESERVE-STOCK";
    public static final String CALCULATE_TOTAL = "CALCULATE-TOTAL";
    public static final String LEGACY_DISCOUNT = "LEGACY-DISCOUNT";
    public static final String SAVE_ORDER = "SAVE-ORDER";
    public static final String SEND_CONFIRMATION = "SEND-CONFIRMATION";
    public static final String RECORD_AUDIT = "RECORD-AUDIT";

    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String DEFAULT_DESCRIPTION = "Alta de pedido";
    public static final String DEFAULT_VALUE = "SIN-ID";
    public static final String DEFAULT_EXCEPTION = "Fallo desconocido";
}
