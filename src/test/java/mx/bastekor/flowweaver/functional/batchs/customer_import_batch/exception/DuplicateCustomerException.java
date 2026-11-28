package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.exception;

public class DuplicateCustomerException extends RuntimeException {

    public DuplicateCustomerException(String message) {
        super(message);
    }
}
