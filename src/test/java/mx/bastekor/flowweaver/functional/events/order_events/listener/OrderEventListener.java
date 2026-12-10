package mx.bastekor.flowweaver.functional.events.order_events.listener;

import mx.bastekor.flowweaver.functional.events.order_events.dto.OrderPlacedEvent;
import mx.bastekor.flowweaver.functional.events.order_events.gateway.OrderEventNotificationGateway;
import mx.bastekor.flowweaver.functional.events.order_events.service.OrderEventStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Listener asíncrono real: hereda el ThreadContainer del publicador. */
@Component("orderEventListener")
public class OrderEventListener {

    @Autowired
    private OrderEventStore store;

    @Autowired
    private OrderEventNotificationGateway gateway;

    @Async("flowWeaverExecutor")
    @EventListener
    public void onOrderPlaced(OrderPlacedEvent event) {
        store.append(event);
        gateway.send(event);
    }
}
