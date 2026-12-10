package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HttpResult {

    private int status;
    private String body;
    private long durationMs;
}
