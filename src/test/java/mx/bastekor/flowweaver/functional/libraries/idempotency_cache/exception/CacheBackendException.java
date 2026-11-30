package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.exception;

public class CacheBackendException extends RuntimeException {

    public CacheBackendException(String message) {
        super(message);
    }
}
