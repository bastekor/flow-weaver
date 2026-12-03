package mx.bastekor.flowweaver.functional.events.order_events.service;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants;
import mx.bastekor.flowweaver.functional.events.order_events.dto.OrderPlacedEvent;
import org.springframework.stereotype.Component;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component("orderEventStore")
public class OrderEventStore {

    private final AtomicInteger received = new AtomicInteger();
    private volatile CountDownLatch processed = new CountDownLatch(1);

    public void reset() {
        received.set(0);
        processed = new CountDownLatch(1);
    }

    @AuditTrail(
            businessLogCode = OrderEventConstants.PUBLISH_ORDER_EVENT,
            code = OrderEventConstants.STORE_ORDER_EVENT,
            mode = Mode.DYNAMIC,
            defaultValue = "SIN-EVENTO"
    )
    public String append(OrderPlacedEvent event) {
        received.incrementAndGet();
        processed.countDown();
        return "STORED-" + event.getOrderId();
    }

    public int received() {
        return received.get();
    }

    public void awaitProcessed() {
        try {
            if (!processed.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("El listener asíncrono no procesó el evento");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrumpido esperando el listener asíncrono", e);
        }
    }
}
