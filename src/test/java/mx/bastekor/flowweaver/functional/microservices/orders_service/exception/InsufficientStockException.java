package mx.bastekor.flowweaver.functional.microservices.orders_service.exception;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
