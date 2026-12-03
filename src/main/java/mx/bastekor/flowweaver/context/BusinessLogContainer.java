package mx.bastekor.flowweaver.context;

import lombok.Getter;
import lombok.Setter;
import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.enums.StatusEnum;
import mx.bastekor.flowweaver.util.Util;

import java.time.Instant;

import static java.time.Instant.now;
import static java.util.UUID.randomUUID;

public class BusinessLogContainer {

    private Instant end;
    private final Instant start;

    @Getter
    private final String id;
    @Getter
    private final String code;
    @Getter
    private final String group;
    @Getter
    private final String correlationId;

    @Setter
    @Getter
    private BusinessLog businessLog;
    @Setter
    @Getter
    private String exitSignature;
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

    public BusinessLogContainer(String correlationId, String group, String code) {
        this.start = now();
        this.id = randomUUID().toString();
        this.group = group;
        this.code = code;
        this.correlationId = correlationId;
    }

    public String getDuration() {
        if (this.end == null) {
            this.end = now();
        }
        return Util.getDuration(start, end);
    }
}