package mx.bastekor.flowweaver.dto;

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
public class DataParamDTO {
    /** Propiedad "custom" */
    private String key;
    /** Valor a buscar mediante SPeL "custom" (no Spring) como valor de "key" */
    private String value;
    /** Valor estático (default) a asignar en caso de no encontrar el valor en "value" */
    private String defaultValue;
}