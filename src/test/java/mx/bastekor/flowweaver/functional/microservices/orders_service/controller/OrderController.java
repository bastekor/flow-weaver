package mx.bastekor.flowweaver.functional.microservices.orders_service.controller;

import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderRequest;
import mx.bastekor.flowweaver.functional.microservices.orders_service.dto.OrderResponse;
import mx.bastekor.flowweaver.functional.microservices.orders_service.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class OrderController {

    @Autowired
    private OrderService orderService;

    public OrderResponse createOrder(OrderRequest request) {
        return orderService.createOrder(request);
    }

    public OrderResponse cancelOrder(String orderId) {
        return orderService.cancelOrder(orderId);
    }
}
