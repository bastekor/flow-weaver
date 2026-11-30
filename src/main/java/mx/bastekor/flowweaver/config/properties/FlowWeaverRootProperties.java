package mx.bastekor.flowweaver.config.properties;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import mx.bastekor.flowweaver.dto.AuditTrailDTO;
import mx.bastekor.flowweaver.dto.BusinessLogDTO;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@Setter
@Getter
@ToString
@ConfigurationProperties(prefix = "flow-weaver")
public class FlowWeaverRootProperties {
    private Map<String, BusinessLogDTO> businessLogs;
    private Map<String, AuditTrailDTO> auditTrails;
}