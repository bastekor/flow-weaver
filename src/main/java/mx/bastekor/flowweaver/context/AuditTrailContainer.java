package mx.bastekor.flowweaver.context;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.util.Util;

import java.time.Instant;
import java.util.UUID;

import static java.time.Instant.now;

@ToString
public class AuditTrailContainer {

    private Instant end;
    private final Instant start;

    @Getter
    private final String id;
    @Setter
    @Getter
    private String code;
    @Setter
    @Getter
    private String group;
    @Setter
    @Getter
    private String correlationId;
    @Setter
    @Getter
    private String businessLogCode;

    @Setter
    @Getter
    private AuditTrail auditTrail;
    @Setter
    @Getter
    private String entrySignature; // firma de entrada del metodo
    @Setter
    @Getter
    private String exitSignature; // firma de salida del metodo
    @Setter
    @Getter
    private String originThreadName;
    @Setter
    @Getter
    private String interceptedThreadName;
    @Setter
    @Getter
    private StatusEnum status;
    @Setter
    @Getter
    private String response;

    public AuditTrailContainer() {
        this.start = now();
        this.id = UUID.randomUUID().toString();
    }

    public String getDuration() {
        if (this.end == null) {
            this.end = now();
        }
        return Util.getDuration(start, end);
    }

    public void fillInFields(String group, String businessLogCode, String correlationId, String code) {
        this.setGroup(group);
        this.setBusinessLogCode(businessLogCode);
        this.setCorrelationId(correlationId);
        this.setCode(code);
    }
}
