package mx.bastekor.flowweaver.functional.microservices.orders_service.exception;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(String message) {
        super(message);
    }
}
