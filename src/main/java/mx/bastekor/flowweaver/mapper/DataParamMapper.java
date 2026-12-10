package mx.bastekor.flowweaver.mapper;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import mx.bastekor.flowweaver.annotation.DataParam;
import mx.bastekor.flowweaver.dto.DataParamDTO;

import java.util.ArrayList;
import java.util.List;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DataParamMapper {

    /**
     * Método encargado de crear un array de {@link DataParamDTO} a partir de un array de {@link DataParam}.
     *
     * @param dataParams Array de {@link DataParam}.
     * @return Array de {@link DataParamDTO}, o {@code null} si no hay elementos.
     */
    public static DataParamDTO[] createDataParamsDTO(DataParam[] dataParams) {
        if (dataParams == null || dataParams.length == 0) {
            return null;
        }

        List<DataParamDTO> result = new ArrayList<>();
        for (DataParam dataParam : dataParams) {
            if (dataParam != null) {
                result.add(createDataParamDTO(dataParam));
            }
        }
        return result.isEmpty() ? null : result.toArray(new DataParamDTO[0]);
    }

    /**
     * Método encargado de crear un {@link DataParamDTO} a partir de un {@link DataParam}.
     *
     * @param dataParam {@link DataParam}.
     * @return {@link DataParamDTO}.
     */
    private static DataParamDTO createDataParamDTO(DataParam dataParam) {
        return new DataParamDTO(dataParam.key(), dataParam.value(), dataParam.defaultValue());
    }
}