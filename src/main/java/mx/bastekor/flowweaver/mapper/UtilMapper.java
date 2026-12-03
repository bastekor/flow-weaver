package mx.bastekor.flowweaver.mapper;

import mx.bastekor.flowweaver.dto.AuditTrailDTO;
import mx.bastekor.flowweaver.dto.BusinessLogDTO;
import mx.bastekor.flowweaver.dto.DataParamDTO;
import mx.bastekor.flowweaver.dto.DataParamsDTO;
import mx.bastekor.flowweaver.helper.MergeHelper;
import org.mapstruct.InheritConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueMappingStrategy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

@Mapper(
        componentModel = "spring",
        imports = {MergeHelper.class},
        nullValueMapMappingStrategy = NullValueMappingStrategy.RETURN_NULL
)
public interface UtilMapper {

    default DataParamDTO mergeDataParamDTO(final DataParamDTO priority, final DataParamDTO fallback) {
        if (priority == null) return fallback;
        if (fallback == null) return priority;
        return mergeDataParamDTOInternal(priority, fallback);
    }

    @Mapping(target = "key", expression = "java(MergeHelper.resolve(priority.getKey(), fallback.getKey()))")
    @Mapping(target = "value", expression = "java(MergeHelper.resolve(priority.getValue(), fallback.getValue()))")
    @Mapping(target = "defaultValue", expression = "java(MergeHelper.resolve(priority.getDefaultValue(), fallback.getDefaultValue()))")
    DataParamDTO mergeDataParamDTOInternal(DataParamDTO priority, DataParamDTO fallback);

    default DataParamDTO[] mergeDataParamDTOArrays(DataParamDTO[] priority, DataParamDTO[] fallback) {
        Map<String, DataParamDTO> fallbackIndex = new HashMap<>();
        if (fallback != null) {
            for (DataParamDTO f : fallback) {
                if (f != null && isNotBlank(f.getKey())) {
                    fallbackIndex.put(f.getKey(), f);
                }
            }
        }

        List<DataParamDTO> result = new ArrayList<>();
        Set<String> matchedKeys = new HashSet<>();

        if (priority != null) {
            for (DataParamDTO p : priority) {
                if (p == null || isBlank(p.getKey())) continue;
                DataParamDTO f = fallbackIndex.get(p.getKey());
                if (f != null) {
                    result.add(mergeDataParamDTO(p, f));
                    matchedKeys.add(p.getKey());
                } else {
                    result.add(p);
                }
            }
        }

        for (Map.Entry<String, DataParamDTO> entry : fallbackIndex.entrySet()) {
            if (!matchedKeys.contains(entry.getKey())) {
                result.add(entry.getValue());
            }
        }

        return result.isEmpty() ? null : result.toArray(new DataParamDTO[0]);
    }

    default DataParamsDTO mergeDataParamsDTO(final DataParamsDTO priority, final DataParamsDTO fallback) {
        if (priority == null) return fallback;
        if (fallback == null) return priority;
        return mergeDataParamsDTOInternal(priority, fallback);
    }

    @Mapping(target = "dataIn", expression = "java(mergeDataParamDTOArrays(priority.getDataIn(), fallback.getDataIn()))")
    @Mapping(target = "dataOut", expression = "java(mergeDataParamDTOArrays(priority.getDataOut(), fallback.getDataOut()))")
    @Mapping(target = "dataInOut", expression = "java(mergeDataParamDTOArrays(priority.getDataInOut(), fallback.getDataInOut()))")
    DataParamsDTO mergeDataParamsDTOInternal(DataParamsDTO priority, DataParamsDTO fallback);

    default BusinessLogDTO mergeBusinessLogDTO(final BusinessLogDTO priority, final BusinessLogDTO fallback) {
        if (priority == null) return fallback;
        if (fallback == null) return priority;
        return mergeBusinessLogDTOInternal(priority, fallback);
    }

    @InheritConfiguration(name = "mergeDataParamsDTOInternal")
    @Mapping(target = "correlationId", ignore = true)
    @Mapping(target = "group", expression = "java(MergeHelper.resolve(priority.getGroup(), fallback.getGroup()))")
    @Mapping(target = "code", expression = "java(MergeHelper.resolve(priority.getCode(), fallback.getCode()))")
    @Mapping(target = "description", expression = "java(MergeHelper.resolve(priority.getDescription(), fallback.getDescription()))")
    @Mapping(target = "defaultDescription", expression = "java(MergeHelper.resolve(priority.getDefaultDescription(), fallback.getDefaultDescription()))")
    @Mapping(target = "value", expression = "java(MergeHelper.resolve(priority.getValue(), fallback.getValue()))")
    @Mapping(target = "defaultValue", expression = "java(MergeHelper.resolve(priority.getDefaultValue(), fallback.getDefaultValue()))")
    @Mapping(target = "exception", expression = "java(MergeHelper.resolve(priority.getException(), fallback.getException()))")
    @Mapping(target = "defaultException", expression = "java(MergeHelper.resolve(priority.getDefaultException(), fallback.getDefaultException()))")
    @Mapping(target = "mode", expression = "java(MergeHelper.resolve(priority.getMode(), fallback.getMode()))")
    BusinessLogDTO mergeBusinessLogDTOInternal(BusinessLogDTO priority, BusinessLogDTO fallback);

    default AuditTrailDTO mergeAuditTrailDTO(final AuditTrailDTO priority, final AuditTrailDTO fallback) {
        if (priority == null) return fallback;
        if (fallback == null) return priority;
        return mergeAuditTrailDTOInternal(priority, fallback);
    }

    @InheritConfiguration(name = "mergeBusinessLogDTOInternal")
    @Mapping(target = "businessLogCode", expression = "java(MergeHelper.resolve(priority.getBusinessLogCode(), fallback.getBusinessLogCode()))")
    AuditTrailDTO mergeAuditTrailDTOInternal(AuditTrailDTO priority, AuditTrailDTO fallback);
}
