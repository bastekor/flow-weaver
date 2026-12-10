package mx.bastekor.flowweaver.exception;

import lombok.Getter;
import mx.bastekor.flowweaver.enums.StatusEnum;

@Getter
public class FlowWeaverException extends RuntimeException {

    private final StatusEnum status;
    private final boolean recoverable;

    public FlowWeaverException(String message, StatusEnum status) {
        this(message, status, false);
    }

    public FlowWeaverException(String message, StatusEnum status, boolean recoverable) {
        super(message);
        this.status = status;
        this.recoverable = recoverable;
    }

    public FlowWeaverException(String message, StatusEnum status, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.recoverable = false;
    }
}