package mx.bastekor.flowweaver.functional.batchs.customer_import_batch.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerRow {

    private int line;
    private String name;
    private String email;
}
