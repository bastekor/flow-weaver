package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CacheRequest {

    private String keyPrefix;
    private String payload;
    private Map<String, String> metadata;
}
