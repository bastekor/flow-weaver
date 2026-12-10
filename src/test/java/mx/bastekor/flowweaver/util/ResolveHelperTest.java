package mx.bastekor.flowweaver.util;

import mx.bastekor.flowweaver.dto.BusinessLogDTO;
import mx.bastekor.flowweaver.dto.DataDTO;
import mx.bastekor.flowweaver.dto.DataParamDTO;
import mx.bastekor.flowweaver.dto.DataParamsDTO;
import mx.bastekor.flowweaver.dto.RequestDTO;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResolveHelperTest {

    @Test
    void resolveData_withoutInOut_usesInAndOut() {
        DataParamsDTO dtos = new DataParamsDTO();
        dtos.setDataIn(new DataParamDTO[]{new DataParamDTO("clientId", "request.clientId", "CLI-0")});
        dtos.setDataOut(new DataParamDTO[]{new DataParamDTO("status", "response.status", "NONE")});

        DataDTO data = ResolveHelper.resolveData(jsonRequest(), jsonResponse(), dtos, new HashMap<>());

        assertNull(data.getDataInOut());
        assertEquals("CLI-1", data.getDataIn().get("clientId"));
        assertEquals("OK", data.getDataOut().get("status"));
    }

    @Test
    void resolveData_withoutData_returnsAllNull() {
        DataDTO data = ResolveHelper.resolveData(jsonRequest(), jsonResponse(), new DataParamsDTO(), new HashMap<>());

        assertNull(data.getDataIn());
        assertNull(data.getDataOut());
        assertNull(data.getDataInOut());
    }

    @Test
    void resolveData_withEmptyInOut_usesInAndOut() {
        DataParamsDTO dtos = new DataParamsDTO();
        dtos.setDataIn(new DataParamDTO[]{new DataParamDTO("clientId", "request.clientId", "CLI-0")});
        dtos.setDataOut(new DataParamDTO[]{new DataParamDTO("status", "response.status", "NONE")});
        dtos.setDataInOut(new DataParamDTO[0]);

        DataDTO data = ResolveHelper.resolveData(jsonRequest(), jsonResponse(), dtos, new HashMap<>());

        assertNull(data.getDataInOut());
        assertEquals("CLI-1", data.getDataIn().get("clientId"));
        assertEquals("OK", data.getDataOut().get("status"));
    }

    @Test
    void resolveData_withInOut_ignoresInAndOut() {
        DataParamsDTO dtos = new DataParamsDTO();
        dtos.setDataIn(new DataParamDTO[]{new DataParamDTO("clientId", "request.clientId", "CLI-0")});
        dtos.setDataOut(new DataParamDTO[]{new DataParamDTO("status", "response.status", "NONE")});
        dtos.setDataInOut(new DataParamDTO[]{
                new DataParamDTO("clientId", "request.clientId", "CLI-0"),
                new DataParamDTO("status", "response.status", "NONE")
        });

        DataDTO data = ResolveHelper.resolveData(jsonRequest(), jsonResponse(), dtos, new HashMap<>());

        assertNull(data.getDataIn());
        assertNull(data.getDataOut());
        assertEquals("CLI-1", data.getDataInOut().get("clientId"));
        assertEquals("OK", data.getDataInOut().get("status"));
    }

    @Test
    void resolveData_nullElementsIgnored() {
        DataParamsDTO dtos = new DataParamsDTO();
        dtos.setDataIn(new DataParamDTO[]{null});
        dtos.setDataOut(new DataParamDTO[]{new DataParamDTO("status", "response.status", "NONE")});

        DataDTO data = ResolveHelper.resolveData(jsonRequest(), jsonResponse(), dtos, new HashMap<>());

        assertNull(data.getDataIn());
        assertEquals("OK", data.getDataOut().get("status"));
    }

    @Test
    void resolveResult_usesExceptionFieldsWhenExceptionNodePresent() {
        BusinessLogDTO dto = new BusinessLogDTO();
        dto.setException("exception.message");
        dto.setDefaultException("sin mensaje");
        dto.setValue("response.status");
        dto.setDefaultValue("SIN_STATUS");

        String result = ResolveHelper.resolveResult(jsonRequest(), "{\"exception\":{\"message\":\"BOOM\"}}", dto, new HashMap<>());

        assertEquals("BOOM", result);
    }

    @Test
    void resolveResult_usesValueFieldsWhenNoException() {
        BusinessLogDTO dto = new BusinessLogDTO();
        dto.setException("exception.message");
        dto.setDefaultException("sin mensaje");
        dto.setValue("response.status");
        dto.setDefaultValue("SIN_STATUS");

        String result = ResolveHelper.resolveResult(jsonRequest(), jsonResponse(), dto, new HashMap<>());

        assertEquals("OK", result);
    }

    @Test
    void resolveDescription_blankExpressionUsesTrimmedDefault() {
        BusinessLogDTO dto = new BusinessLogDTO();
        dto.setDescription(" ");
        dto.setDefaultDescription("  descripción por default  ");

        assertEquals("descripción por default",
                ResolveHelper.resolveDescription(jsonRequest(), jsonResponse(), dto, new HashMap<>()));
    }

    @Test
    void fillAppInfo_prefersFirstNonBlankProperty() {
        Environment environment = mock(Environment.class);
        when(environment.getProperty("info.app.name")).thenReturn("  ");
        when(environment.getProperty("spring.application.name")).thenReturn("Flow Weaver");
        RequestDTO requestDTO = new RequestDTO();

        ResolveHelper.fillAppInfo(requestDTO, environment);

        assertEquals("Flow Weaver", requestDTO.getAppName());
        assertNull(requestDTO.getAppVersion());
    }

    private static String jsonRequest() {
        return "{\"_fields\":{\"request\":{\"clientId\":\"CLI-1\"}}}";
    }

    private static String jsonResponse() {
        return "{\"response\":{\"status\":\"OK\"}}";
    }
}
