package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportRequest {

    private String source;
    private List<CustomerRow> rows;
    private Map<String, String> metadata;
}
