package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImportResponse {

    private int imported;
    private int skipped;
    private String reportId;
}
