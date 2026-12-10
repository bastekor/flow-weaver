package mx.bastekor.flowweaver.functional.events.order_events.service;

import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants;
import mx.bastekor.flowweaver.functional.events.order_events.dto.OrderPlacedEvent;
import mx.bastekor.flowweaver.functional.events.order_events.exception.EventStoreException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.DEFAULT_DESCRIPTION;
import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.DEFAULT_EXCEPTION;
import static mx.bastekor.flowweaver.functional.events.order_events.constant.OrderEventConstants.DEFAULT_VALUE;

@Service("orderEventPublisher")
public class OrderEventPublisher {

    @Autowired
    private ApplicationEventPublisher applicationEventPublisher;

    @Autowired
    private OrderEventStore store;

    @BusinessLog(
            group = OrderEventConstants.GROUP,
            code = OrderEventConstants.PUBLISH_ORDER_EVENT,
            mode = Mode.MERGED,
            description = "event.customerId",
            defaultDescription = DEFAULT_DESCRIPTION,
            value = "response",
            defaultValue = DEFAULT_VALUE,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public String publish(OrderPlacedEvent event) {
        store.reset();
        applicationEventPublisher.publishEvent(event);
        return "PUBLISHED-" + event.getOrderId();
    }

    @BusinessLog(
            group = OrderEventConstants.GROUP,
            code = OrderEventConstants.REPLAY_ORDER_EVENT,
            value = "response",
            defaultValue = DEFAULT_VALUE
    )
    public String replay(String orderId) {
        return "REPLAY-" + orderId;
    }

    @BusinessLog(
            group = OrderEventConstants.GROUP,
            code = OrderEventConstants.PUBLISH_ORDER_EVENT,
            mode = Mode.MERGED,
            exception = "exception.message",
            defaultException = DEFAULT_EXCEPTION
    )
    public String publishFailure(String orderId) {
        throw new EventStoreException("Evento inválido: " + orderId);
    }
}
