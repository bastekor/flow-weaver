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

    /**
     * Omite las claves cuyo valor sea {@code null}.
     * <p>
     * No afecta valores vacíos ni cadenas de solo espacios; para eso está
     * {@link #skipBlanks}. Si {@link #skipNullsAndBlanks} está activo, esta
     * propiedad se ignora.
     * </p>
     */
    private boolean skipNulls = false;

    /**
     * Omite los valores vacíos o de solo espacios.
     * <p>
     * Los valores {@code null} se conservan; para quitarlos usa
     * {@link #skipNulls} o {@link #skipNullsAndBlanks}. Si
     * {@link #skipNullsAndBlanks} está activo, esta propiedad se ignora.
     * </p>
     */
    private boolean skipBlanks = false;

    /**
     * Omite en una sola pasada los valores {@code null}, vacíos y de solo
     * espacios.
     * <p>
     * Tiene precedencia sobre {@link #skipNulls} y {@link #skipBlanks}: cuando
     * está activo, ambas se descartan.
     * </p>
     */
    private boolean skipNullsAndBlanks = false;

    /**
     * Claves finales del frame que se excluirán de la salida.
     * <p>
     * El match es exacto y sensible a mayúsculas: no se normaliza el estilo ni
     * se infieren prefijos. Para un {@code @DataParam} declarado con
     * {@code key = "userId"} en {@code dataOut}, la clave a excluir es
     * {@code data_out_userId}, no {@code userId} ni {@code user_id}.
     * </p>
     * <p>
     * Esta lista solo filtra el frame ({@code fields}); no filtra
     * {@code requestDTO.getResolutions()} ni la sección de errores.
     * </p>
     */
    private List<String> excludedKeys = new ArrayList<>();

    /**
     * Sufijos de las claves de {@code dataIn} que se excluirán del frame.
     * <p>
     * Cada entrada se usa literal y la librería antepone el prefijo
     * {@code data_in_} para formar la clave final. Por ejemplo, con
     * {@code key = "userId"} en la anotación, la entrada debe ser
     * {@code userId} y se excluirá {@code data_in_userId}. No se debe incluir
     * el prefijo ni usar snake_case si la anotación declaró camelCase.
     * </p>
     * <p>
     * La clave padre {@code data_in} no se excluye con esta lista; para eso
     * usa {@link #excludedKeys}. Una entrada que no aparezca en el frame
     * genera el mismo {@code WARN} que {@link #excludedKeys}.
     * </p>
     */
    private List<String> excludeDataInKeys = new ArrayList<>();

    /**
     * Sufijos de las claves de {@code dataOut} que se excluirán del frame.
     * <p>
     * Cada entrada se usa literal y la librería antepone el prefijo
     * {@code data_out_} para formar la clave final. Por ejemplo, con
     * {@code key = "userId"} en la anotación, la entrada debe ser
     * {@code userId} y se excluirá {@code data_out_userId}.
     * </p>
     * <p>
     * La clave padre {@code data_out} no se excluye con esta lista; para eso
     * usa {@link #excludedKeys}. Una entrada que no aparezca en el frame
     * genera el mismo {@code WARN} que {@link #excludedKeys}.
     * </p>
     */
    private List<String> excludeDataOutKeys = new ArrayList<>();

    /**
     * Sufijos de las claves de {@code dataInOut} que se excluirán del frame.
     * <p>
     * Cada entrada se usa literal y la librería antepone el prefijo
     * {@code data_in_out_} para formar la clave final. Por ejemplo, con
     * {@code key = "currency"} en la anotación, la entrada debe ser
     * {@code currency} y se excluirá {@code data_in_out_currency}.
     * </p>
     * <p>
     * La clave padre {@code data_in_out} no se excluye con esta lista; para
     * eso usa {@link #excludedKeys}. Una entrada que no aparezca en el frame
     * genera el mismo {@code WARN} que {@link #excludedKeys}.
     * </p>
     */
    private List<String> excludeDataInOutKeys = new ArrayList<>();

    private boolean showErrors = false;
}
