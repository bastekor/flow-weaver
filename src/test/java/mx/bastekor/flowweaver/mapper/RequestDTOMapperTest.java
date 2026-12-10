package mx.bastekor.flowweaver.mapper;

import mx.bastekor.flowweaver.annotation.AuditTrail;
import mx.bastekor.flowweaver.annotation.BusinessLog;
import mx.bastekor.flowweaver.config.properties.FlowWeaverRootProperties;
import mx.bastekor.flowweaver.context.AuditTrailContainer;
import mx.bastekor.flowweaver.context.BusinessLogContainer;
import mx.bastekor.flowweaver.dto.AuditTrailDTO;
import mx.bastekor.flowweaver.dto.BusinessLogDTO;
import mx.bastekor.flowweaver.dto.RequestDTO;
import mx.bastekor.flowweaver.enums.Mode;
import mx.bastekor.flowweaver.enums.Phase;
import mx.bastekor.flowweaver.enums.StatusEnum;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;

import java.util.Map;

import static mx.bastekor.flowweaver.factory.TestFactory.aBusinessLogContainer;
import static mx.bastekor.flowweaver.factory.TestFactory.aBusinessLogDTO;
import static mx.bastekor.flowweaver.factory.TestFactory.anAuditTrailContainer;
import static mx.bastekor.flowweaver.factory.TestFactory.anAuditTrailDTO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestDTOMapperTest {

    @Mock
    private FlowWeaverRootProperties rootProperties;
    @Mock
    private UtilMapper utilMapper;
    @Mock
    private Environment environment;
    @Mock
    private BusinessLog businessLog;
    @Mock
    private AuditTrail auditTrail;

    @InjectMocks
    private RequestDTOMapper mapper = new RequestDTOMapperImpl();

    @Test
    void resolveBusinessLog_static_usesAnnotation() {
        when(businessLog.mode()).thenReturn(Mode.STATIC);

        BusinessLogDTO result = mapper.resolveBusinessLog(businessLogContainer());

        assertEquals("GROUP", result.getGroup());
        assertEquals("CODE", result.getCode());
        assertEquals(Mode.STATIC, result.getMode());
    }

    @Test
    void resolveBusinessLog_dynamic_usesProperties() {
        when(businessLog.mode()).thenReturn(Mode.DYNAMIC);
        BusinessLogDTO dynamic = aBusinessLogDTO("GROUP", "CODE", Mode.DYNAMIC);
        when(rootProperties.getBusinessLogs()).thenReturn(Map.of("CODE", dynamic));

        BusinessLogDTO result = mapper.resolveBusinessLog(businessLogContainer());

        assertSame(dynamic, result);
    }

    @Test
    void resolveBusinessLog_dynamicWithoutConfig_returnsNull() {
        when(businessLog.mode()).thenReturn(Mode.DYNAMIC);

        assertNull(mapper.resolveBusinessLog(businessLogContainer()));
    }

    @Test
    void resolveBusinessLog_mergedWithoutDynamic_usesAnnotation() {
        when(businessLog.mode()).thenReturn(Mode.MERGED);

        BusinessLogDTO result = mapper.resolveBusinessLog(businessLogContainer());

        assertEquals(Mode.MERGED, result.getMode());
        assertEquals("CODE", result.getCode());
    }

    @Test
    void resolveBusinessLog_mergedWithDynamic_prioritizesDynamic() {
        when(businessLog.mode()).thenReturn(Mode.MERGED);
        BusinessLogDTO dynamic = aBusinessLogDTO("GROUP", "CODE", Mode.MERGED);
        BusinessLogDTO merged = aBusinessLogDTO("GROUP", "CODE", Mode.MERGED);
        when(rootProperties.getBusinessLogs()).thenReturn(Map.of("CODE", dynamic));
        when(utilMapper.mergeBusinessLogDTO(any(), any())).thenReturn(merged);

        BusinessLogDTO result = mapper.resolveBusinessLog(businessLogContainer());

        assertSame(merged, result);
        verify(utilMapper).mergeBusinessLogDTO(any(), any());
    }

    @Test
    void resolveAuditTrail_static_usesAnnotation() {
        when(auditTrail.mode()).thenReturn(Mode.STATIC);

        AuditTrailDTO result = mapper.resolveAuditTrail(auditTrailContainer());

        assertEquals("PARENT", result.getBusinessLogCode());
        assertEquals("GROUP", result.getGroup());
        assertEquals("AT", result.getCode());
        assertEquals(Mode.STATIC, result.getMode());
    }

    @Test
    void resolveAuditTrail_dynamic_usesProperties() {
        when(auditTrail.mode()).thenReturn(Mode.DYNAMIC);
        AuditTrailDTO dynamic = anAuditTrailDTO("PARENT", "GROUP", "AT", Mode.DYNAMIC);
        when(rootProperties.getAuditTrails()).thenReturn(Map.of("AT", dynamic));

        AuditTrailDTO result = mapper.resolveAuditTrail(auditTrailContainer());

        assertSame(dynamic, result);
    }

    @Test
    void resolveAuditTrail_dynamicWithoutConfig_returnsNull() {
        when(auditTrail.mode()).thenReturn(Mode.DYNAMIC);

        assertNull(mapper.resolveAuditTrail(auditTrailContainer()));
    }

    @Test
    void resolveAuditTrail_mergedWithoutDynamic_usesAnnotation() {
        when(auditTrail.mode()).thenReturn(Mode.MERGED);

        AuditTrailDTO result = mapper.resolveAuditTrail(auditTrailContainer());

        assertEquals(Mode.MERGED, result.getMode());
        assertEquals("AT", result.getCode());
    }

    @Test
    void resolveAuditTrail_mergedWithDynamic_prioritizesDynamic() {
        when(auditTrail.mode()).thenReturn(Mode.MERGED);
        AuditTrailDTO dynamic = anAuditTrailDTO("PARENT", "GROUP", "AT", Mode.MERGED);
        AuditTrailDTO merged = anAuditTrailDTO("PARENT", "GROUP", "AT", Mode.MERGED);
        when(rootProperties.getAuditTrails()).thenReturn(Map.of("AT", dynamic));
        when(utilMapper.mergeAuditTrailDTO(any(), any())).thenReturn(merged);

        AuditTrailDTO result = mapper.resolveAuditTrail(auditTrailContainer());

        assertSame(merged, result);
        verify(utilMapper).mergeAuditTrailDTO(any(), any());
    }

    @Test
    void buildBusinessLog_nullDto_returnsNull() {
        assertNull(mapper.build(new BusinessLogContainer("ID", "GROUP", "CODE"), null));
    }

    @Test
    void buildBusinessLog_setsExitPhaseStatusModeAndResolutions() {
        BusinessLogContainer container = new BusinessLogContainer("ID", "GROUP", "CODE");
        container.setStatus(StatusEnum.SOURCE_SUCCESS);
        container.setExitSignature("{}");
        container.setResponse("{}");
        BusinessLogDTO dto = aBusinessLogDTO("GROUP", "CODE", Mode.STATIC);

        RequestDTO result = mapper.build(container, dto);

        assertEquals("ID", result.getId());
        assertEquals(Phase.EXIT, result.getPhase());
        assertEquals(StatusEnum.SOURCE_SUCCESS.name(), result.getStatus());
        assertEquals(Mode.STATIC.name(), result.getMode());
        assertNotNull(result.getResolutions());
    }

    @Test
    void buildBusinessLog_withNullStatusAndMode_keepsNulls() {
        BusinessLogContainer container = new BusinessLogContainer("ID", "GROUP", "CODE");
        container.setExitSignature("{}");
        container.setResponse("{}");
        BusinessLogDTO dto = aBusinessLogDTO();
        dto.setMode(null);

        RequestDTO result = mapper.build(container, dto);

        assertNull(result.getStatus());
        assertNull(result.getMode());
    }

    @Test
    void buildAuditTrail_withoutResponse_setsEntryPhase() {
        AuditTrailContainer container = new AuditTrailContainer();
        container.setGroup("GROUP");
        container.setBusinessLogCode("PARENT");
        container.setCode("AT");
        container.setCorrelationId("ID");
        container.setEntrySignature("entry");
        container.setStatus(StatusEnum.SOURCE_SUCCESS);
        AuditTrailDTO dto = anAuditTrailDTO("PARENT", "GROUP", "AT", Mode.STATIC);

        RequestDTO result = mapper.build(container, dto);

        assertEquals(Phase.ENTRY, result.getPhase());
        assertEquals("ID", result.getId());
        assertEquals(StatusEnum.SOURCE_SUCCESS.name(), result.getStatus());
    }

    @Test
    void buildAuditTrail_withBlankEntrySignature_fallsBackToExitSignature() {
        AuditTrailContainer container = new AuditTrailContainer();
        container.setGroup("GROUP");
        container.setBusinessLogCode("PARENT");
        container.setCode("AT");
        container.setCorrelationId("ID");
        container.setEntrySignature(" ");
        container.setExitSignature("{\"_fields\":{\"request\":{\"clientId\":\"FROM_EXIT\"}}}");
        container.setStatus(StatusEnum.SOURCE_SUCCESS);
        AuditTrailDTO dto = anAuditTrailDTO(d -> {
            d.setDescription("request.clientId");
            d.setMode(Mode.STATIC);
        });

        RequestDTO result = mapper.build(container, dto);

        assertEquals("FROM_EXIT", result.getDescription());
        assertEquals(Phase.ENTRY, result.getPhase());
    }

    @Test
    void defaultRequestDTO_usesErrorIdentity() {
        assertEquals("ID_ERR#", mapper.defaultRequestDTO().getId());
        assertEquals("GC_ERR#", mapper.defaultRequestDTO().getGroup());
        assertEquals("C_ERR#", mapper.defaultRequestDTO().getCode());
    }

    private BusinessLogContainer businessLogContainer() {
        return aBusinessLogContainer("ID", "GROUP", "CODE", businessLog);
    }

    private AuditTrailContainer auditTrailContainer() {
        return anAuditTrailContainer("GROUP", "PARENT", "AT", auditTrail);
    }
}
