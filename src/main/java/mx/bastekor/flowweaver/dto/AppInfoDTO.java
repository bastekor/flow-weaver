package mx.bastekor.flowweaver.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Setter
@Getter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@JsonPropertyOrder({"app_name", "app_version", "app_description", "host_name", "ip_address", "instance_id", "region", "zone"})
public class AppInfoDTO {
    @JsonProperty("app_name")
    private String appName;
    @JsonProperty("app_version")
    private String appVersion;
    @JsonProperty("app_description")
    private String appDescription;
    @JsonProperty("host_name")
    private String hostName;
    @JsonProperty("ip_address")
    private String ipAddress;
    @JsonProperty("instance_id")
    private String instanceId;
    @JsonProperty("region")
    private String region;
    @JsonProperty("zone")
    private String zone;
}