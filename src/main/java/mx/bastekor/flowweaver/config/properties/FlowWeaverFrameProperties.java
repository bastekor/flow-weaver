package mx.bastekor.flowweaver.config.properties;

import lombok.Getter;
import lombok.Setter;
import mx.bastekor.flowweaver.enums.OutputMode;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

import static mx.bastekor.flowweaver.enums.OutputMode.DUAL_LINE;

@Getter
@Setter
@ConfigurationProperties(prefix = "flow-weaver.frame")
public class FlowWeaverFrameProperties {
    private OutputMode outputMode = DUAL_LINE;
    private String entrySeparator = "|";
    private String pairSeparator = "=";
    private boolean skipNulls = false;
    private boolean skipBlanks = false;
    private List<String> excludedKeys = new ArrayList<>();
    private boolean showErrors = false;
}
