package mx.bastekor.flowweaver.functional.libraries.resilient_http_client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class HttpRequestSpec {

    private String url;
    private String method;
    private Map<String, String> headers;
}
