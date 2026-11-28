package mx.bastekor.flowweaver.functional.libraries.idempotency_cache.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CacheResult {

    private boolean hit;
    private String value;
    private int version;
}
